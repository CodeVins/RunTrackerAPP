package com.example.project;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    // 로딩 화면 표시 시간 (3초)
    private static final long SPLASH_DURATION = 3000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 화면 전체를 채우는 테마 적용 (선택 사항)
        // getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
        //         WindowManager.LayoutParams.FLAG_FULLSCREEN);

        setContentView(R.layout.activity_splash);

        // 일정 시간 후 다음 화면으로 이동
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                // TODO: 로그인 상태에 따라 LoginActivity 또는 MainActivity로 이동 로직 구현
                // 현재는 LoginActivity로 바로 이동한다고 가정
                Intent intent = new Intent(SplashActivity.this, LoginActivity.class);
                startActivity(intent);
                finish(); // 현재 Activity를 종료하여 뒤로 가기 버튼으로 돌아오지 않게 함
            }
        }, SPLASH_DURATION);
    }
}