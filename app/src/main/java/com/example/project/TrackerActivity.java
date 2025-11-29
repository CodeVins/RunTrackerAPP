package com.example.project;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.example.project.services.TrackingService;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 지도 위에 내 위치 / 이동 경로를 보여주고,
 * TrackingService 와 통신해서
 * - 거리
 * - 시간
 * - 페이스
 * 를 UI에 표시하는 액티비티.
 */
public class TrackerActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 100;

    private GoogleMap mMap;
    private Polyline runningPolyline;
    private FusedLocationProviderClient fusedLocationClient;

    private TextView tvDistance, tvTime, tvPace, tvGpsStatus;
    private Button btnStartStop;
    private ImageButton btnBackOverlay;

    private boolean isTracking = false;

    // 서비스 → 액티비티 브로드캐스트 수신자
    private RunUpdateReceiver updateReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tracker);

        tvDistance = findViewById(R.id.tv_distance);
        tvTime = findViewById(R.id.tv_time);
        tvPace = findViewById(R.id.tv_pace);
        tvGpsStatus = findViewById(R.id.tv_gps_status);
        btnStartStop = findViewById(R.id.btn_start_stop);
        btnBackOverlay = findViewById(R.id.btn_back_overlay);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager()
                        .findFragmentById(R.id.map_fragment_container);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // 러닝 시작/종료 버튼
        btnStartStop.setOnClickListener(v -> {
            if (isTracking) {
                stopRun();
            } else {
                startRun();
            }
        });

        // 뒤로가기 버튼
        btnBackOverlay.setOnClickListener(v -> finish());
        registerRunReceiver();
        // 위치 권한 확인
        checkLocationPermissions();
    }

    // ===================== BroadcastReceiver 등록/해제 =====================

    @Override
    protected void onResume() {
        super.onResume();

    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            LocalBroadcastManager.getInstance(this)
                    .unregisterReceiver(updateReceiver);
        } catch (Exception ignored) {}
    }

    /**
     * TrackingService 가 보내는 ACTION_UPDATE_UI 브로드캐스트를 받기 위해
     * 액티비티가 보이는 동안에만 Receiver 를 등록한다.
     */
    private void registerRunReceiver() {
        updateReceiver = new RunUpdateReceiver();
        IntentFilter filter = new IntentFilter(TrackingService.ACTION_UPDATE_UI);

        LocalBroadcastManager.getInstance(this)   // <-- 여기
                .registerReceiver(updateReceiver, filter);
    }

    // ===================== 지도 준비 완료 콜백 =====================

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        PolylineOptions polylineOptions = new PolylineOptions()
                .color(ContextCompat.getColor(this, R.color.blue_600))
                .width(15f);

        runningPolyline = mMap.addPolyline(polylineOptions);

        enableMyLocation();

        // 최초 카메라 위치를 "현재 위치"로 맞추기
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) {
                    LatLng me = new LatLng(loc.getLatitude(), loc.getLongitude());
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(me, 17f));
                }
            });
        }
    }

    // 새로 받은 경로 리스트로 지도 선 업데이트 + 카메라 이동
    private void updatePolyline(List<Location> pathPoints) {
        if (mMap == null || pathPoints == null || pathPoints.isEmpty()) return;

        List<LatLng> latLngs = new ArrayList<>();
        for (Location loc : pathPoints) {
            latLngs.add(new LatLng(loc.getLatitude(), loc.getLongitude()));
        }

        runningPolyline.setPoints(latLngs);

        LatLng last = latLngs.get(latLngs.size() - 1);
        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(last, 17f));
    }

    // ===================== 위치 권한 =====================

    private void checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE
            );
        } else {
            enableMyLocation();
        }
    }

    private void enableMyLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                if (mMap != null) {
                    mMap.setMyLocationEnabled(true);
                }
            } catch (SecurityException ignored) {}
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation();
            } else {
                Toast.makeText(this, "위치 권한이 필요합니다.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ===================== 런 컨트롤 =====================

    private void startRun() {
        Intent i = new Intent(this, TrackingService.class);
        i.setAction(TrackingService.ACTION_START_RUN);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(i);
        } else {
            startService(i);
        }

        isTracking = true;
        btnStartStop.setText("러닝 종료");
        btnStartStop.setBackgroundTintList(
                ContextCompat.getColorStateList(this, R.color.red_500)
        );
        tvGpsStatus.setText("GPS 수신중");
    }

    private void stopRun() {
        Intent i = new Intent(this, TrackingService.class);
        i.setAction(TrackingService.ACTION_STOP_RUN);
        startService(i);

        isTracking = false;
        btnStartStop.setEnabled(false);

        Toast.makeText(this, "러닝 기록을 저장 중입니다…", Toast.LENGTH_SHORT).show();
        btnStartStop.postDelayed(this::finish, 1500);
    }

    // ===================== 서비스 → UI 브로드캐스트 수신자 =====================

    public class RunUpdateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {

            Log.d("UI_TEST", "브로드캐스트 수신됨");

            if (!(context instanceof TrackerActivity)) return;
            TrackerActivity activity = (TrackerActivity) context;

            if (!TrackingService.ACTION_UPDATE_UI.equals(intent.getAction())) return;

            activity.handleRunUpdate(intent);
        }
    }
    public void handleRunUpdate(Intent intent) {

        float distanceM = intent.getFloatExtra(TrackingService.EXTRA_DISTANCE, 0f);
        long timeMs    = intent.getLongExtra(TrackingService.EXTRA_TIME, 0L);
        List<Location> path =
                intent.getParcelableArrayListExtra(TrackingService.EXTRA_PATH_POINTS);

        // ------- 텍스트 UI 업데이트 -------
        float distanceKm = distanceM / 1000f;
        tvDistance.setText(String.format(Locale.ENGLISH, "%.2f", distanceKm));
        tvTime.setText(formatTime(timeMs));
        Log.d("UI_VALUES", "distanceM=" + distanceM + ", timeMs=" + timeMs + ", pathSize=" +
                (path == null ? "null" : path.size()));
        double totalMinutes = timeMs / 1000.0 / 60.0;
        if (distanceKm > 0 && totalMinutes > 0) {
            double pace = totalMinutes / distanceKm;
            int paceMin = (int) pace;
            int paceSec = (int) ((pace - paceMin) * 60);
            tvPace.setText(String.format(Locale.ENGLISH, "%d'%02d\"", paceMin, paceSec));
        } else {
            tvPace.setText("--'--");
        }

        // 지도 경로
        if (path != null && !path.isEmpty()) {
            updatePolyline(path);
        }
    }


    // 시간 포맷팅 (ms → "MM:SS" or "HH:MM:SS")
    private String formatTime(long timeMs) {
        long seconds = timeMs / 1000;
        long minutes = seconds / 60;
        seconds %= 60;
        long hours = minutes / 60;
        minutes %= 60;

        if (hours > 0) {
            return String.format(Locale.ENGLISH, "%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format(Locale.ENGLISH, "%02d:%02d", minutes, seconds);
        }
    }
}
