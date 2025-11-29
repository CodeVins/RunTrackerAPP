package com.example.project;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.example.project.models.UserProfile;

public class LoginActivity extends AppCompatActivity {

    private boolean isLoginMode = true;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView tvTitle;
    private TextView tvSubtitle;
    private LinearLayout layoutLoginForm;
    private LinearLayout layoutSignupForm;
    private Button btnSubmit;
    private Button btnToggleAuth;

    private EditText etLoginEmail;
    private EditText etLoginPassword;

    // 회원가입 필드
    private EditText etSignupName;
    private EditText etSignupAge;
    private EditText etSignupHeight; // 추가됨
    private EditText etSignupWeight; // 추가됨
    private Spinner spinnerSignupGender;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initializeViews();
        setupGenderSpinner();
        updateUiMode();

        btnToggleAuth.setOnClickListener(v -> {
            isLoginMode = !isLoginMode;
            updateUiMode();
        });

        btnSubmit.setOnClickListener(v -> handleSubmit());
    }

    @Override
    public void onStart() {
        super.onStart();
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if(currentUser != null){
            navigateToMain(currentUser.getUid());
        }
    }

    private void initializeViews() {
        tvTitle = findViewById(R.id.tv_title);
        tvSubtitle = findViewById(R.id.tv_subtitle);
        layoutLoginForm = findViewById(R.id.layout_login_form);
        layoutSignupForm = findViewById(R.id.layout_signup_form);
        btnSubmit = findViewById(R.id.btn_submit);
        btnToggleAuth = findViewById(R.id.btn_toggle_auth);

        etLoginEmail = findViewById(R.id.et_login_email);
        etLoginPassword = findViewById(R.id.et_login_password);

        etSignupName = findViewById(R.id.et_signup_name);
        etSignupAge = findViewById(R.id.et_signup_age);
        etSignupHeight = findViewById(R.id.et_signup_height); // 추가됨
        etSignupWeight = findViewById(R.id.et_signup_weight); // 추가됨
        spinnerSignupGender = findViewById(R.id.spinner_signup_gender);
    }

    private void setupGenderSpinner() {
        String[] genders = new String[]{"남성", "여성"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, genders);
        spinnerSignupGender.setAdapter(adapter);
        spinnerSignupGender.setSelection(0);
    }

    private void updateUiMode() {
        if (isLoginMode) {
            tvTitle.setText("환영합니다!");
            tvSubtitle.setText("오늘도 힘차게 달려볼까요?");
            layoutLoginForm.setVisibility(View.VISIBLE);
            layoutSignupForm.setVisibility(View.GONE);
            btnSubmit.setText("로그인");
            btnToggleAuth.setText("아직 계정이 없으신가요? 회원가입");
        } else {
            tvTitle.setText("회원가입");
            tvSubtitle.setText("블루런과 함께 스마트한 러닝을 시작하세요");
            layoutLoginForm.setVisibility(View.VISIBLE);
            layoutSignupForm.setVisibility(View.VISIBLE);
            btnSubmit.setText("가입하기");
            btnToggleAuth.setText("이미 계정이 있으신가요? 로그인");
        }
    }

    private void handleSubmit() {
        if (isLoginMode) {
            loginUser();
        } else {
            registerUser();
        }
    }

    private void loginUser() {
        String email = etLoginEmail.getText().toString().trim();
        String password = etLoginPassword.getText().toString();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "이메일과 비밀번호를 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        Toast.makeText(LoginActivity.this, "로그인 성공!", Toast.LENGTH_SHORT).show();
                        if (user != null) {
                            navigateToMain(user.getUid());
                        }
                    } else {
                        Toast.makeText(LoginActivity.this, "로그인 실패: 정보를 확인해주세요.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void registerUser() {
        String name = etSignupName.getText().toString().trim();
        String ageStr = etSignupAge.getText().toString().trim();
        String heightStr = etSignupHeight.getText().toString().trim(); // 추가
        String weightStr = etSignupWeight.getText().toString().trim(); // 추가
        String gender = spinnerSignupGender.getSelectedItem().toString();

        // 입력값 검증
        if (name.isEmpty() || ageStr.isEmpty() || heightStr.isEmpty() || weightStr.isEmpty()) {
            Toast.makeText(this, "모든 정보를 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        int age, height, weight;
        try {
            age = Integer.parseInt(ageStr);
            height = Integer.parseInt(heightStr); // 추가
            weight = Integer.parseInt(weightStr); // 추가
        } catch (NumberFormatException e) {
            Toast.makeText(this, "나이, 키, 몸무게는 숫자만 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        String email = etLoginEmail.getText().toString().trim();
        String password = etLoginPassword.getText().toString();

        if (email.isEmpty() || password.isEmpty() || password.length() < 6) {
            Toast.makeText(this, "유효한 이메일과 6자리 이상의 비밀번호를 입력해주세요.", Toast.LENGTH_LONG).show();
            return;
        }

        // Firebase 계정 생성 및 저장
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            // 입력받은 값으로 프로필 생성
                            UserProfile newUserProfile = new UserProfile(name, age, gender, weight, height);
                            saveUserProfileToFirestore(user.getUid(), newUserProfile);

                            Toast.makeText(LoginActivity.this, "회원가입 성공!", Toast.LENGTH_SHORT).show();
                            navigateToMain(user.getUid());
                        }
                    } else {
                        Toast.makeText(LoginActivity.this, "회원가입 실패: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserProfileToFirestore(String uid, UserProfile profile) {
        db.collection("user_profiles").document(uid).set(profile)
                .addOnSuccessListener(aVoid -> Log.d("Firestore", "Profile saved"))
                .addOnFailureListener(e -> Log.w("Firestore", "Error saving profile", e));
    }

    private void navigateToMain(String uid) {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.putExtra("USER_ID", uid);
        startActivity(intent);
        finish();
    }
}