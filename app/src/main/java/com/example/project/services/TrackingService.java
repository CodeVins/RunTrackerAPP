package com.example.project.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.example.project.R;
import com.example.project.TrackerActivity;
import com.example.project.models.RunRecord;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 러닝 중 위치를 계속 받아서
 * - 총 거리
 * - 경과 시간
 * 을 계산하고
 * 1) TrackerActivity 로 브로드캐스트로 UI 업데이트를 보내고
 * 2) 러닝 종료 시 Firestore 에 기록을 저장하는 서비스.
 */
public class TrackingService extends Service {

    // ============= 브로드캐스트 액션 / 엑스트라 키 =============

    // 액티비티에서 서비스를 제어할 때 사용하는 액션
    public static final String ACTION_START_RUN = "com.example.project.action.START_RUN";
    public static final String ACTION_PAUSE_RUN = "com.example.project.action.PAUSE_RUN";
    public static final String ACTION_RESUME_RUN = "com.example.project.action.RESUME_RUN";
    public static final String ACTION_STOP_RUN  = "com.example.project.action.STOP_RUN";

    // 서비스 → 액티비티 UI 업데이트용 액션
    public static final String ACTION_UPDATE_UI = "com.example.project.action.UPDATE_UI";

    // 서비스 → 액티비티 로 보내는 데이터 키
    public static final String EXTRA_DISTANCE    = "EXTRA_DISTANCE";      // float, meter
    public static final String EXTRA_TIME        = "EXTRA_TIME";          // long, ms
    public static final String EXTRA_PATH_POINTS = "EXTRA_PATH_POINTS";   // ArrayList<Location>

    // ============= 로그 / 알림 관련 =============
    private static final String TAG = "TrackingService";
    private static final String CHANNEL_ID = "run_tracking_channel";

    // ============= Firebase =============
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String userId;

    // ============= 위치 관련 =============
    private FusedLocationProviderClient fusedClient;
    private LocationCallback locationCallback;
    private Location lastLocation;

    // ============= 러닝 데이터 =============
    private final ArrayList<Location> pathPoints = new ArrayList<>();
    private long elapsedTimeInSeconds = 0L; // 경과 시간 (초)
    private float totalDistanceM = 0f;      // 총 거리 (meter)
    private boolean isPaused = false;

    // ============= 타이머 (1초마다 갱신) =============
    private ScheduledExecutorService scheduler;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "onCreate()");

        fusedClient = LocationServices.getFusedLocationProviderClient(this);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            userId = mAuth.getCurrentUser().getUid();
        } else {
            Log.w(TAG, "로그인된 유저 없음 → 기록 저장은 건너뜀");
        }

        createNotificationChannel();
        setupLocationCallback();
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        String action = (intent != null) ? intent.getAction() : null;
        Log.d(TAG, "onStartCommand() action=" + action);

        if (action != null) {
            switch (action) {
                case ACTION_START_RUN:
                    startRun();
                    break;
                case ACTION_PAUSE_RUN:
                    pauseRun();
                    break;
                case ACTION_RESUME_RUN:
                    resumeRun();
                    break;
                case ACTION_STOP_RUN:
                    stopRun();
                    break;
            }
        }

        // 서비스가 강제로 죽어도 가능한 한 다시 살아나도록
        return START_STICKY;
    }

    private void startRun() {
        Log.d(TAG, "startRun() 호출");

        startForeground(1, buildNotification());

        // 러닝 데이터 초기화
        elapsedTimeInSeconds = 0L;
        totalDistanceM = 0f;
        pathPoints.clear();
        lastLocation = null;
        isPaused = false;

        requestLocationUpdates();

        // 1초마다 경과 시간 증가 + UI 브로드캐스트
        if (scheduler == null) {
            scheduler = Executors.newSingleThreadScheduledExecutor();
            scheduler.scheduleAtFixedRate(() -> {
                if (!isPaused) {
                    elapsedTimeInSeconds++;
                    sendUpdateBroadcast(); // 매초 시간 업데이트 방송
                }
            }, 1, 1, TimeUnit.SECONDS);
        }
    }

    private void pauseRun() {
        if (!isPaused) {
            isPaused = true;
            fusedClient.removeLocationUpdates(locationCallback);
            Log.d(TAG, "일시정지됨");
        }
    }

    private void resumeRun() {
        if (isPaused) {
            isPaused = false;
            requestLocationUpdates();
            Log.d(TAG, "다시시작됨");
        }
    }

    private void stopRun() {
        Log.d(TAG, "stopRun() 호출");

        fusedClient.removeLocationUpdates(locationCallback);

        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }

        // 최소 10초 이상 진행했고, 로그인 상태인 경우만 저장
        if (elapsedTimeInSeconds >= 10 && userId != null) {
            saveRunToFirestore();
        } else {
            Log.d(TAG, String.format("시간이 너무 짧거나(%d초) userId 없음 → 기록 저장 안 함", elapsedTimeInSeconds));
        }

        stopForeground(true);
        stopSelf();
    }

    private void requestLocationUpdates() {
        LocationRequest req =
                new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
                        .setMinUpdateIntervalMillis(1000)
                        .setMaxUpdateDelayMillis(2000)
                        .build();

        try {
            fusedClient.requestLocationUpdates(
                    req,
                    locationCallback,
                    Looper.getMainLooper()
            );
        } catch (SecurityException e) {
            Log.e(TAG, "위치 권한 없음, requestLocationUpdates 실패", e);
            Toast.makeText(this, "위치 권한이 없어 추적을 시작할 수 없습니다.", Toast.LENGTH_SHORT).show();
            stopSelf();
        }
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                // isPaused 상태여도 일단 콜백은 올 수 있으므로, 내부에서 한 번 더 체크
                if (isPaused) return;
                for (Location loc : result.getLocations()) {
                    handleNewLocation(loc);
                }
            }
        };
    }

    private void handleNewLocation(Location newLoc) {
        if (newLoc == null) return;

        if (lastLocation != null) {
            float delta = lastLocation.distanceTo(newLoc);  // m 단위
            if (delta > 1f) { // 노이즈 제거: 1m 이상 움직였을 때만 누적
                totalDistanceM += delta;
            }
        }

        pathPoints.add(newLoc);
        lastLocation = newLoc;

        // 위치가 들어올 때마다도 바로 UI 업데이트 (거리, 경로 갱신)
        sendUpdateBroadcast();
    }

    private void sendUpdateBroadcast() {
        Intent i = new Intent(ACTION_UPDATE_UI);

        i.putExtra(EXTRA_DISTANCE, totalDistanceM);
        i.putExtra(EXTRA_TIME, elapsedTimeInSeconds * 1000); // ms로 변환
        i.putParcelableArrayListExtra(EXTRA_PATH_POINTS, new ArrayList<>(pathPoints));

        LocalBroadcastManager.getInstance(this).sendBroadcast(i);
    }

    private void saveRunToFirestore() {
        long elapsedTimeMs = this.elapsedTimeInSeconds * 1000;

        int calories = (int) ((totalDistanceM / 1000f) * 60); // 칼로리: 1km 당 60kcal 가정

        long seconds = elapsedTimeMs / 1000;
        long minutes = seconds / 60;
        seconds %= 60;
        long hours = minutes / 60;
        minutes %= 60;

        String timeStr;
        if (hours > 0) {
            timeStr = String.format(Locale.ENGLISH, "%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            timeStr = String.format(Locale.ENGLISH, "%02d:%02d", minutes, seconds);
        }

        RunRecord record = new RunRecord(
                null,
                totalDistanceM / 1000f,   // km
                timeStr,
                calories,
                Timestamp.now()
        );

        db.collection("users")
                .document(userId)
                .collection("runs")
                .add(record)
                .addOnSuccessListener(ref ->
                        Log.d(TAG, "러닝 기록 저장 성공: " + ref.getId()))
                .addOnFailureListener(e ->
                        Log.e(TAG, "러닝 기록 저장 실패", e));
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "Running Tracking",
                            NotificationManager.IMPORTANCE_LOW);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent i = new Intent(this, TrackerActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this,
                0,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("러닝 기록 중")
                .setContentText("위치를 추적하는 중입니다…")
                .setSmallIcon(R.drawable.ic_app_logo) // TODO: 앱 아이콘으로 변경
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        // 바인딩 사용 안 함
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "onDestroy()");
        // 서비스가 어떤 이유로든 종료될 때 리소스 정리
        fusedClient.removeLocationUpdates(locationCallback);
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdownNow();
        }
    }
}
