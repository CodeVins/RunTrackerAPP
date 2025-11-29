package com.example.project;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import com.example.project.models.RunRecord;
import com.example.project.models.UserProfile;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    private PieChart pieChart;
    private TextView tvTotalCalories;
    private TextView tvUserName; // 사용자 이름 뷰
    private TextView tvProfileInitial; // 프로필 이니셜 뷰
    private LinearLayout layoutRecentRuns;
    private ImageButton btnLogout;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String userId;

    // 데이터 저장소
    private UserProfile currentUserProfile; // 초기값 null
    private final List<WeeklyCalorieData> weeklyData = new ArrayList<>();
    private final List<RunRecord> recentRuns = new ArrayList<>();

    // Chart Colors
    private final int[] CHART_COLORS = new int[]{
            Color.parseColor("#93c5fd"), Color.parseColor("#60a5fa"), Color.parseColor("#3b82f6"),
            Color.parseColor("#2563eb"), Color.parseColor("#1d4ed8"), Color.parseColor("#1e40af"),
            Color.parseColor("#1e3a8a")
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        userId = getIntent().getStringExtra("USER_ID");

        if (userId == null || userId.isEmpty()) {
            if (mAuth.getCurrentUser() != null) {
                userId = mAuth.getCurrentUser().getUid();
            } else {
                Toast.makeText(this, "로그인이 필요합니다.", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        // 뷰 초기화
        tvTotalCalories = findViewById(R.id.tv_total_calories);
        pieChart = findViewById(R.id.pie_chart_calories);
        layoutRecentRuns = findViewById(R.id.layout_recent_runs);
        tvUserName = findViewById(R.id.tv_user_name);
        tvProfileInitial = findViewById(R.id.tv_profile_initial);
        btnLogout = findViewById(R.id.btn_logout);

        // 로그아웃 버튼
        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Toast.makeText(MainActivity.this, "로그아웃되었습니다.", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        // 초기 화면 설정 (데이터 로드 전 빈 값 표시)
        tvTotalCalories.setText("0");
        tvUserName.setText("회원님");
        tvProfileInitial.setText("");

        loadUserProfile();
        setupActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRunningData(); // 화면 복귀 시 데이터 갱신
    }

    private void loadUserProfile() {
        db.collection("user_profiles").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        currentUserProfile = documentSnapshot.toObject(UserProfile.class);
                        if (currentUserProfile != null) {
                            updateHeaderInfo();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading user profile", e);
                });
    }

    private void updateHeaderInfo() {
        if (currentUserProfile != null) {
            String name = currentUserProfile.getName();
            if (name != null && !name.isEmpty()) {
                tvUserName.setText(name + "님");
                String initial = name.substring(0, 1).toUpperCase(Locale.ROOT);
                tvProfileInitial.setText(initial);
            }
        }
    }

    private void loadRunningData() {
        // 이번 주 시작 시간 계산 (일요일 0시 기준)
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        Date startOfWeek = calendar.getTime();

        // 런닝 기록 로드 (최신순 20개 - 통계용으로 넉넉하게 가져옴)
        db.collection("users").document(userId)
                .collection("runs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    recentRuns.clear();
                    weeklyData.clear();

                    long totalCalories = 0;
                    long[] dailyCalories = new long[7]; // 월(0) ~ 일(6) 인덱스 매핑용
                    boolean hasDataThisWeek = false;

                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        RunRecord run = document.toObject(RunRecord.class);
                        run.setId(document.getId());

                        // 최근 기록 리스트에는 상위 7개만 추가
                        if (recentRuns.size() < 7) {
                            recentRuns.add(run);
                        }

                        // 이번 주 데이터 집계
                        if (run.getTimestamp() != null) {
                            Date runDate = run.getTimestamp().toDate();
                            if (runDate.after(startOfWeek)) {
                                totalCalories += run.getCalories();
                                hasDataThisWeek = true;

                                // 요일별 칼로리 합산 (Calendar: 일=1, 월=2 ... 토=7)
                                // 우리가 원하는 순서: 월(0), 화(1), ... 토(5), 일(6)
                                Calendar cal = Calendar.getInstance();
                                cal.setTime(runDate);
                                int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);

                                // 인덱스 변환 로직: (dayOfWeek + 5) % 7
                                // 일(1) -> 6, 월(2) -> 0, 화(3) -> 1 ...
                                int index = (dayOfWeek + 5) % 7;
                                dailyCalories[index] += run.getCalories();
                            }
                        }
                    }

                    // 차트 데이터 구성
                    String[] days = {"월", "화", "수", "목", "금", "토", "일"};
                    if (hasDataThisWeek) {
                        // 데이터가 있으면 실제 값 입력
                        for (int i = 0; i < 7; i++) {
                            // 0이더라도 그래프 구조 유지를 위해 추가하되, 값이 있으면 반영
                            weeklyData.add(new WeeklyCalorieData(days[i], (int) dailyCalories[i]));
                        }
                    } else {
                        // 데이터가 없으면 모두 똑같은 값으로 설정 (그래프 꽉 차게)
                        for (String day : days) {
                            weeklyData.add(new WeeklyCalorieData(day, 1));
                        }
                    }

                    // UI 업데이트
                    tvTotalCalories.setText(String.valueOf(totalCalories));
                    setupPieChart(hasDataThisWeek); // 데이터 유무 플래그 전달
                    addRecentRunsToLayout();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading running data", e);
                    // 에러 시 기본값 처리
                    tvTotalCalories.setText("0");
                    loadDefaultChartData();
                    setupPieChart(false);
                });
    }

    private void loadDefaultChartData() {
        weeklyData.clear();
        String[] days = {"월", "화", "수", "목", "금", "토", "일"};
        for (String day : days) {
            weeklyData.add(new WeeklyCalorieData(day, 1));
        }
    }

    private void setupPieChart(boolean hasData) {
        pieChart.setUsePercentValues(false);
        pieChart.getDescription().setEnabled(false);
        pieChart.setDrawEntryLabels(false);
        pieChart.setHoleColor(Color.TRANSPARENT);
        pieChart.setHoleRadius(58f);
        pieChart.setTransparentCircleRadius(61f);
        pieChart.setRotationEnabled(false);
        pieChart.setHighlightPerTapEnabled(false);
        pieChart.getLegend().setEnabled(false);

        ArrayList<PieEntry> entries = new ArrayList<>();
        // 데이터가 있는데 0인 값은 그래프에서 안 보이게 하거나, 최소값을 줄 수 있음.
        // 여기서는 있는 그대로 표시
        for (WeeklyCalorieData data : weeklyData) {
            entries.add(new PieEntry((float) data.value, data.name));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Weekly Calories");
        dataSet.setSliceSpace(2f);
        dataSet.setSelectionShift(0f);

        if (hasData) {
            dataSet.setColors(CHART_COLORS); // 데이터가 있으면 파란색 테마
        } else {
            // 데이터가 없으면 회색톤이나 아주 옅은 파란색 단색 혹은 동일 테마 사용
            // 요청하신 대로 "똑같은 값으로 나오게" 하려면 기존 색상 유지해도 무방
            dataSet.setColors(CHART_COLORS);
        }

        dataSet.setDrawValues(false); // 차트 위에 숫자 표시 끔 (깔끔하게)

        PieData data = new PieData(dataSet);
        pieChart.setData(data);
        pieChart.invalidate(); // Refresh
    }

    private void addRecentRunsToLayout() {
        LayoutInflater inflater = LayoutInflater.from(this);
        layoutRecentRuns.removeAllViews();

        if (recentRuns.isEmpty()) {
            TextView emptyView = new TextView(this);
            emptyView.setText("아직 런닝 기록이 없습니다.\n지금 시작해보세요!");
            emptyView.setPadding(0, 64, 0, 64);
            emptyView.setGravity(android.view.Gravity.CENTER);
            emptyView.setTextColor(Color.GRAY);
            layoutRecentRuns.addView(emptyView);
            return;
        }

        for (RunRecord run : recentRuns) {
            View recordView = inflater.inflate(R.layout.run_record_item, layoutRecentRuns, false);

            TextView tvDate = recordView.findViewById(R.id.tv_run_date);
            TextView tvDistance = recordView.findViewById(R.id.tv_run_distance);
            TextView tvTime = recordView.findViewById(R.id.tv_run_time);
            TextView tvCalories = recordView.findViewById(R.id.tv_run_calories);

            // 날짜 표시
            String dateStr = "-";
            if (run.getTimestamp() != null) {
                Date date = run.getTimestamp().toDate();
                Calendar cal = Calendar.getInstance();
                cal.setTime(date);

                Calendar today = Calendar.getInstance();
                if (cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                        cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) {
                    dateStr = "오늘";
                } else {
                    dateStr = (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.DAY_OF_MONTH);
                }
            }

            tvDate.setText(dateStr);
            tvDistance.setText(String.format(Locale.ENGLISH, "%.1f km", run.getDistance()));
            tvTime.setText(run.getTime());
            tvCalories.setText(String.format(Locale.ENGLISH, "%d kcal", run.getCalories()));

            layoutRecentRuns.addView(recordView);
        }
    }

    private void setupActionButtons() {
        // 1. 코스 추천
        setupActionButton(R.id.btn_recommend_course, R.drawable.ic_course_recommendation, R.color.green_100, R.color.green_700, "코스 추천", v -> {
            Intent intent = new Intent(MainActivity.this, CourseActivity.class);
            startActivity(intent);
        });

        // 2. 칼로리 계산
        setupActionButton(R.id.btn_calorie_calculator, R.drawable.ic_calorie_calculator, R.color.orange_100, R.color.orange_600, "칼로리 계산", v -> {
            Intent intent = new Intent(MainActivity.this, CalorieActivity.class);
            startActivity(intent);
        });

        // 3. 러닝 시작
        setupActionButton(R.id.btn_start_running, R.drawable.ic_running_person, R.color.blue_100, R.color.blue_600, "러닝 시작", v -> {
            Intent intent = new Intent(MainActivity.this, TrackerActivity.class);
            startActivity(intent);
        });
    }

    private void setupActionButton(int includeId, int iconResId, int bgColorResId, int iconTintResId, String text, View.OnClickListener listener) {
        LinearLayout layout = findViewById(includeId);

        ImageView iconView = layout.findViewById(R.id.icon_action);
        iconView.setImageResource(iconResId);
        iconView.setBackgroundResource(R.drawable.bg_action_icon_circle);
        iconView.getBackground().setTint(ContextCompat.getColor(this, bgColorResId));
        iconView.setColorFilter(ContextCompat.getColor(this, iconTintResId));

        TextView textView = layout.findViewById(R.id.text_action);
        textView.setText(text);

        layout.setOnClickListener(listener);
    }

    private static class WeeklyCalorieData {
        String name;
        int value;
        public WeeklyCalorieData(String name, int value) {
            this.name = name;
            this.value = value;
        }
    }
}