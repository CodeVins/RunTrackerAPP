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
import android.view.View;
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

public class TrackerActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 100;

    private GoogleMap mMap;
    private Polyline runningPolyline;
    private FusedLocationProviderClient fusedLocationClient;

    private TextView tvDistance, tvTime, tvPace, tvGpsStatus;
    private Button btnStartStop, btnPauseResume; // 일시정지 버튼 추가
    private ImageButton btnBackOverlay;

    private boolean isTracking = false;
    private boolean isPaused = false; // 일시정지 상태 변수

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
        btnPauseResume = findViewById(R.id.btn_pause_resume); // 레이아웃에 추가한 버튼
        btnBackOverlay = findViewById(R.id.btn_back_overlay);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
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

        // 일시정지/재개 버튼
        btnPauseResume.setOnClickListener(v -> {
            if (isPaused) {
                resumeRun();
            } else {
                pauseRun();
            }
        });

        btnBackOverlay.setOnClickListener(v -> finish());

        registerRunReceiver();
        checkLocationPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 리시버가 등록 안되어 있을 때를 대비해 다시 등록
        if (updateReceiver == null) {
            registerRunReceiver();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 앱이 보이지 않을 때는 리소스 낭비 방지를 위해 리시버 해제
        if (updateReceiver != null) {
            try {
                LocalBroadcastManager.getInstance(this).unregisterReceiver(updateReceiver);
                updateReceiver = null; // 참조 제거
            } catch (Exception ignored) {}
        }
    }

    private void registerRunReceiver() {
        updateReceiver = new RunUpdateReceiver();
        IntentFilter filter = new IntentFilter(TrackingService.ACTION_UPDATE_UI);
        LocalBroadcastManager.getInstance(this).registerReceiver(updateReceiver, filter);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        PolylineOptions polylineOptions = new PolylineOptions()
                .color(ContextCompat.getColor(this, R.color.blue_600))
                .width(15f);
        runningPolyline = mMap.addPolyline(polylineOptions);
        enableMyLocation();

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) {
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(loc.getLatitude(), loc.getLongitude()), 17f));
                }
            });
        }
    }

    private void updatePolyline(List<Location> pathPoints) {
        if (mMap == null || pathPoints == null || pathPoints.isEmpty()) return;
        List<LatLng> latLngs = new ArrayList<>();
        for (Location loc : pathPoints) {
            latLngs.add(new LatLng(loc.getLatitude(), loc.getLongitude()));
        }
        runningPolyline.setPoints(latLngs);
        if (!isPaused) { // 일시정지 중에는 카메라 이동 안함
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLngs.get(latLngs.size() - 1), 17f));
        }
    }

    private void checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            enableMyLocation();
        }
    }

    private void enableMyLocation() {
        if (mMap != null && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            try {
                mMap.setMyLocationEnabled(true);
            } catch (SecurityException ignored) {}
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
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
        isPaused = false;
        btnStartStop.setText("러닝 종료");
        btnStartStop.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red_500));
        btnPauseResume.setVisibility(View.VISIBLE);
        btnPauseResume.setText("일시정지");
        tvGpsStatus.setText("GPS 수신중");
    }

    private void pauseRun() {
        Intent i = new Intent(this, TrackingService.class);
        i.setAction(TrackingService.ACTION_PAUSE_RUN);
        startService(i);

        isPaused = true;
        btnPauseResume.setText("다시시작");
        tvGpsStatus.setText("일시정지됨");
    }

    private void resumeRun() {
        Intent i = new Intent(this, TrackingService.class);
        i.setAction(TrackingService.ACTION_RESUME_RUN);
        startService(i);

        isPaused = false;
        btnPauseResume.setText("일시정지");
        tvGpsStatus.setText("GPS 수신중");
    }

    private void stopRun() {
        Intent i = new Intent(this, TrackingService.class);
        i.setAction(TrackingService.ACTION_STOP_RUN);
        startService(i);

        isTracking = false;
        isPaused = false;
        btnStartStop.setEnabled(false);
        btnPauseResume.setVisibility(View.GONE);

        Toast.makeText(this, "러닝 기록을 저장 중입니다…", Toast.LENGTH_SHORT).show();
        btnStartStop.postDelayed(this::finish, 1500);
    }

    // ===================== 서비스 → UI 브로드캐스트 수신자 =====================

    public class RunUpdateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (TrackingService.ACTION_UPDATE_UI.equals(intent.getAction())) {
                handleRunUpdate(intent);
            }
        }
    }

    public void handleRunUpdate(Intent intent) {
        float distanceM = intent.getFloatExtra(TrackingService.EXTRA_DISTANCE, 0f);
        long timeMs = intent.getLongExtra(TrackingService.EXTRA_TIME, 0L);
        ArrayList<Location> path = intent.getParcelableArrayListExtra(TrackingService.EXTRA_PATH_POINTS);

        float distanceKm = distanceM / 1000f;
        tvDistance.setText(String.format(Locale.ENGLISH, "%.2f", distanceKm));
        tvTime.setText(formatTime(timeMs));

        double totalMinutes = timeMs / 1000.0 / 60.0;
        if (distanceKm > 0 && totalMinutes > 0) {
            double pace = totalMinutes / distanceKm;
            int paceMin = (int) pace;
            int paceSec = (int) ((pace - paceMin) * 60);
            tvPace.setText(String.format(Locale.ENGLISH, "%d'%02d\"", paceMin, paceSec));
        } else {
            tvPace.setText("--'--");
        }

        if (path != null && !path.isEmpty()) {
            updatePolyline(path);
        }
    }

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
