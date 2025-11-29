package com.example.project;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.project.models.CalorieResult;
import com.example.project.models.UserProfile;
import com.example.project.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Random;

public class CalorieActivity extends AppCompatActivity {

    private static final String TAG = "CalorieActivity";

    private EditText etWeight, etDistance, etPace;
    private Button btnCalculate;
    private FrameLayout resultContainer, loadingContainer;

    // 결과 카드 뷰 요소
    private TextView tvBurnedCalories, tvFoodEmoji, tvFoodEquivalent, tvDescription;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    // 기본 사용자 프로필 (로딩 전 디폴트 값)
    private UserProfile currentUser = new UserProfile("러너", 25, "남성", 65, 170);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calorie);

        // Firebase 초기화
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // 뷰 초기화
        ImageButton btnBack = findViewById(R.id.btn_back);
        etWeight = findViewById(R.id.et_weight);
        etDistance = findViewById(R.id.et_distance);
        etPace = findViewById(R.id.et_pace);
        btnCalculate = findViewById(R.id.btn_calculate);
        resultContainer = findViewById(R.id.result_container);
        loadingContainer = findViewById(R.id.loading_container);

        // [수정됨] include된 레이아웃 내부의 뷰들도 Activity에서 바로 찾을 수 있습니다.
        // 잘못된 코드: View resultCardView = resultContainer.findViewById(R.layout.calorie_result_card);
        // 올바른 코드: 바로 ID로 찾기
        tvBurnedCalories = findViewById(R.id.tv_burned_calories);
        tvFoodEmoji = findViewById(R.id.tv_food_emoji);
        tvFoodEquivalent = findViewById(R.id.tv_food_equivalent);
        tvDescription = findViewById(R.id.tv_description);

        // 이벤트 리스너
        btnBack.setOnClickListener(v -> finish());
        btnCalculate.setOnClickListener(v -> handleCalculate());

        // 초기 몸무게 설정
        etWeight.setText(String.valueOf(currentUser.getWeight()));

        // 실제 사용자 정보 로드
        loadUserProfile();
    }

    private void loadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;

        String userId = mAuth.getCurrentUser().getUid();
        db.collection("user_profiles").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        UserProfile profile = documentSnapshot.toObject(UserProfile.class);
                        if (profile != null) {
                            currentUser = profile;
                            // 불러온 몸무게로 UI 업데이트
                            etWeight.setText(String.valueOf(currentUser.getWeight()));
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "사용자 정보 로드 실패", e);
                });
    }

    private void handleCalculate() {
        // 입력 값 검증
        String weightStr = etWeight.getText().toString();
        String distanceStr = etDistance.getText().toString();
        String paceStr = etPace.getText().toString();

        if (weightStr.isEmpty() || distanceStr.isEmpty() || paceStr.isEmpty()) {
            Toast.makeText(this, "모든 정보를 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            double weight = Double.parseDouble(weightStr);
            double distance = Double.parseDouble(distanceStr);
            double pace = Double.parseDouble(paceStr);

            setLoading(true);

            // Mock 계산 로직 (2초 후 결과 표시)
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                int burnedCalories = calculateCaloriesMock(weight, distance);
                CalorieResult mockResult = getFoodEquivalentMock(burnedCalories);
                displayResult(mockResult);
                setLoading(false);
            }, 2000);

        } catch (NumberFormatException e) {
            Toast.makeText(this, "유효한 숫자를 입력해주세요.", Toast.LENGTH_SHORT).show();
        }
    }

    private void setLoading(boolean isLoading) {
        if (isLoading) {
            loadingContainer.setVisibility(View.VISIBLE);
            resultContainer.setVisibility(View.GONE);
            btnCalculate.setEnabled(false);
        } else {
            loadingContainer.setVisibility(View.GONE);
            btnCalculate.setEnabled(true);
        }
    }

    private void displayResult(CalorieResult result) {
        if (tvBurnedCalories != null) {
            tvBurnedCalories.setText(String.valueOf(result.getBurnedCalories()));
            tvFoodEmoji.setText(result.getFoodEmoji());
            tvFoodEquivalent.setText(result.getFoodEquivalent());
            tvDescription.setText(result.getDescription());

            resultContainer.setVisibility(View.VISIBLE);
            ObjectAnimator animator = ObjectAnimator.ofFloat(resultContainer, "alpha", 0f, 1f);
            animator.setDuration(500);
            animator.start();
        }
    }


    // --- Mock Calorie Calculation Logic ---

    private int calculateCaloriesMock(double weightKg, double distanceKm) {
        double caloriesPerKm = 1.0 * weightKg;
        return (int) Math.round(caloriesPerKm * distanceKm);
    }

    private CalorieResult getFoodEquivalentMock(int calories) {
        FoodItem[] foods = {
                new FoodItem("삼각김밥", 300, "🍙", "오늘 당신이 태운 에너지는 편의점의 행복입니다!"),
                new FoodItem("신라면", 500, "🍜", "라면 한 그릇, 깔끔하게 태우셨습니다!"),
                new FoodItem("콜라", 150, "🥤", "시원한 콜라 한 캔은 문제 없겠어요."),
                new FoodItem("아메리카노", 10, "☕", "커피를 마시려고 달리셨군요!"),
                new FoodItem("바나나우유", 250, "🥛", "바나나맛 우유 하나 정복 완료!"),
                new FoodItem("돈까스", 900, "🥩", "대단해요! 오늘 저녁은 돈까스입니다.")
        };

        Random random = new Random();

        for (FoodItem food : foods) {
            int ratio = calories / food.calories;
            if (ratio >= 1) {
                String equivalent = food.name + " " + ratio + "개";
                if (ratio == 1) equivalent = food.name + " 1개";
                return new CalorieResult(calories, equivalent, food.emoji, food.description);
            }
        }

        FoodItem lowCalorieFood = foods[random.nextInt(foods.length)];
        return new CalorieResult(
                calories,
                lowCalorieFood.name + " 1/2 개",
                lowCalorieFood.emoji,
                "아직 조금 부족한가요? 아니면 가볍게 달리셨네요!"
        );
    }

    private static class FoodItem {
        String name;
        int calories;
        String emoji;
        String description;

        public FoodItem(String name, int calories, String emoji, String description) {
            this.name = name;
            this.calories = calories;
            this.emoji = emoji;
            this.description = description;
        }
    }
}