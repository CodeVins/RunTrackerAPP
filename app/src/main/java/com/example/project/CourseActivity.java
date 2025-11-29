package com.example.project;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.project.models.CourseRecommendation;
import com.example.project.models.DetailedGuide;
import com.example.project.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CourseActivity extends AppCompatActivity {

    private static final String TAG = "CourseActivity";

    // TODO: [필수] Google AI Studio에서 발급받은 'AIza...'로 시작하는 키를 여기에 붙여넣으세요.
    private static final String GEMINI_API_KEY = "AIzaSyB7qWknB9ScYjUMG2kLuK96nGdN13bOqbU";

    // [수정] 모델 이름을 'gemini-1.5-flash'로 변경
    private static final String MODEL_NAME = "gemini-2.5-flash";

    private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL_NAME + ":generateContent?key=" + GEMINI_API_KEY;

    private EditText etLocation;
    private Button btnSearchCourse;
    private LinearLayout layoutDistanceOptions;
    private FrameLayout resultContainer;

    // 상세 모달 관련 뷰
    private FrameLayout detailOverlayContainer;
    private TextView tvDetailTitle, tvDetailDistance, tvDetailDifficulty, tvDetailDesc, tvDetailPath;
    private TextView tvGuideWarmup, tvGuideMain, tvGuideCooldown, tvDetailPros, tvDetailTips;
    private ImageButton btnCloseDetail;
    private Button btnConfirmDetail;

    private String selectedDistance = "";
    private final String[] distanceOptions = {"3km", "5km", "10km", "하프"};
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_course);

        // 기본 뷰 초기화
        ImageButton btnBack = findViewById(R.id.btn_back);
        etLocation = findViewById(R.id.et_location);
        btnSearchCourse = findViewById(R.id.btn_search_course);
        layoutDistanceOptions = findViewById(R.id.layout_distance_options);
        resultContainer = findViewById(R.id.result_container);

        // 상세 모달 뷰 초기화
        detailOverlayContainer = findViewById(R.id.detail_overlay_container);
        tvDetailTitle = findViewById(R.id.tv_detail_title);
        tvDetailDistance = findViewById(R.id.tv_detail_distance);
        tvDetailDifficulty = findViewById(R.id.tv_detail_difficulty);
        tvDetailDesc = findViewById(R.id.tv_detail_desc);
        tvDetailPath = findViewById(R.id.tv_detail_path);
        tvGuideWarmup = findViewById(R.id.tv_guide_warmup);
        tvGuideMain = findViewById(R.id.tv_guide_main);
        tvGuideCooldown = findViewById(R.id.tv_guide_cooldown);
        tvDetailPros = findViewById(R.id.tv_detail_pros);
        tvDetailTips = findViewById(R.id.tv_detail_tips);
        btnCloseDetail = findViewById(R.id.btn_close_detail);
        btnConfirmDetail = findViewById(R.id.btn_confirm_detail);

        // 리스너 설정
        btnBack.setOnClickListener(v -> finish());
        btnSearchCourse.setOnClickListener(v -> handleSearch());

        // 모달 닫기
        btnCloseDetail.setOnClickListener(v -> detailOverlayContainer.setVisibility(View.GONE));
        btnConfirmDetail.setOnClickListener(v -> detailOverlayContainer.setVisibility(View.GONE));

        createDistanceButtons();
        displayPlaceholder();
    }

    // ... createDistanceButtons, updateDistanceButtonStyles 생략 (이전과 동일) ...
    private void createDistanceButtons() {
        LayoutInflater inflater = LayoutInflater.from(this);
        for (String dist : distanceOptions) {
            Button button = (Button) inflater.inflate(R.layout.distance_button_template, layoutDistanceOptions, false);
            button.setText(dist);
            button.setOnClickListener(v -> {
                if (selectedDistance.equals(dist)) selectedDistance = ""; else selectedDistance = dist;
                updateDistanceButtonStyles();
            });
            layoutDistanceOptions.addView(button);
        }
        updateDistanceButtonStyles();
    }

    private void updateDistanceButtonStyles() {
        for (int i = 0; i < layoutDistanceOptions.getChildCount(); i++) {
            Button button = (Button) layoutDistanceOptions.getChildAt(i);
            String dist = button.getText().toString();
            if (dist.equals(selectedDistance)) {
                button.setBackgroundResource(R.drawable.bg_distance_button_selected);
                button.setTextColor(ContextCompat.getColor(this, R.color.blue_600));
            } else {
                button.setBackgroundResource(R.drawable.bg_distance_button_unselected);
                button.setTextColor(ContextCompat.getColor(this, R.color.light_blue_tint));
            }
        }
    }

    private void handleSearch() {
        if (GEMINI_API_KEY.equals("YOUR_API_KEY_HERE") || GEMINI_API_KEY.isEmpty()) {
            Toast.makeText(this, "API 키를 입력해주세요.", Toast.LENGTH_LONG).show();
            return;
        }
        String location = etLocation.getText().toString().trim();
        if (location.isEmpty()) {
            Toast.makeText(this, "지역을 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        setLoading(true);
        String prompt = createPrompt(location, selectedDistance);
        fetchGeminiRecommendations(prompt);
    }

    private String createPrompt(String location, String distance) {
        String distanceText = distance.isEmpty() ? "" : "각 코스의 거리는 약 " + distance + " 내외로 추천해줘.";
        return String.format(
                "\"%s\" 근처의 최고의 러닝 코스 3곳을 추천해줘. %s\n" +
                        "단순한 장소 추천이 아니라, 실제로 러너들이 뛰는 구체적인 루트를 알려줘야 해.\n" +
                        "JSON 배열 형식으로 반환해줘. 다음 필드를 반드시 포함해:\n" +
                        "- name (코스 이름)\n" +
                        "- distance (예: \"5km\")\n" +
                        "- difficulty (예: \"초급\")\n" +
                        "- description (한 줄 요약)\n" +
                        "- startPoint (출발 지점)\n" +
                        "- endPoint (도착 지점)\n" +
                        "- coursePath (경로 요약, 예: \"백석대 정문 -> 천호지 진입 -> 호수 2바퀴 -> 복귀\")\n" +
                        "- detailedGuide (객체):\n" +
                        "    - warmup (웜업 구간 설명)\n" +
                        "    - main (메인 러닝 구간 설명)\n" +
                        "    - cooldown (쿨다운 구간 설명)\n" +
                        "- pros (문자열 배열, 장점 3가지)\n" +
                        "- tips (꿀팁 한마디)\n" +
                        "Do not use Markdown code blocks. Just raw JSON.",
                location, distanceText
        );
    }

    private void fetchGeminiRecommendations(String prompt) {
        executorService.execute(() -> {
            try {
                JSONObject textPart = new JSONObject().put("text", prompt);
                JSONObject parts = new JSONObject().put("parts", new JSONArray().put(textPart));
                JSONObject content = new JSONObject().put("contents", new JSONArray().put(parts));
                String requestBody = content.toString();

                URL url = new URL(GEMINI_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = requestBody.getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) response.append(line.trim());

                    List<CourseRecommendation> newCourses = parseGeminiResponse(response.toString());
                    new Handler(Looper.getMainLooper()).post(() -> displayCourses(newCourses));
                } else {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        setLoading(false);
                        Toast.makeText(CourseActivity.this, "API 오류: " + responseCode, Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    setLoading(false);
                    Toast.makeText(CourseActivity.this, "네트워크 오류 발생", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private List<CourseRecommendation> parseGeminiResponse(String jsonResponse) {
        List<CourseRecommendation> resultList = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(jsonResponse);
            JSONArray candidates = root.getJSONArray("candidates");
            if (candidates.length() > 0) {
                String rawText = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                rawText = rawText.replace("```json", "").replace("```", "").trim();

                JSONArray coursesArray = new JSONArray(rawText);
                for (int i = 0; i < coursesArray.length(); i++) {
                    JSONObject obj = coursesArray.getJSONObject(i);

                    // DetailedGuide 파싱
                    JSONObject guideObj = obj.getJSONObject("detailedGuide");
                    DetailedGuide guide = new DetailedGuide(
                            guideObj.getString("warmup"),
                            guideObj.getString("main"),
                            guideObj.getString("cooldown")
                    );

                    // Pros 배열 파싱
                    List<String> prosList = new ArrayList<>();
                    JSONArray prosArray = obj.getJSONArray("pros");
                    for(int j=0; j<prosArray.length(); j++) prosList.add(prosArray.getString(j));

                    resultList.add(new CourseRecommendation(
                            obj.getString("name"),
                            obj.getString("distance"),
                            obj.getString("difficulty"),
                            obj.getString("description"),
                            obj.getString("startPoint"),
                            obj.getString("endPoint"),
                            obj.getString("coursePath"),
                            guide,
                            prosList,
                            obj.getString("tips")
                    ));
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Parsing Error", e);
        }
        return resultList;
    }

    private void setLoading(boolean isLoading) {
        if (isLoading) {
            resultContainer.removeAllViews();
            View loadingView = LayoutInflater.from(this).inflate(R.layout.loading_view, resultContainer, false);
            resultContainer.addView(loadingView);
        }
    }

    private void displayPlaceholder() {
        resultContainer.removeAllViews();
        View placeholderView = LayoutInflater.from(this).inflate(R.layout.placeholder_view, resultContainer, false);
        resultContainer.addView(placeholderView);
    }

    private void displayCourses(List<CourseRecommendation> courses) {
        setLoading(false);
        resultContainer.removeAllViews();

        if (courses.isEmpty()) {
            TextView tvNoResults = new TextView(this);
            tvNoResults.setText("코스를 불러오지 못했습니다.");
            resultContainer.addView(tvNoResults);
            return;
        }

        LinearLayout courseList = new LinearLayout(this);
        courseList.setOrientation(LinearLayout.VERTICAL);

        for (CourseRecommendation course : courses) {
            View courseItemView = LayoutInflater.from(this).inflate(R.layout.course_result_item, courseList, false);

            ((TextView) courseItemView.findViewById(R.id.tv_course_name)).setText(course.getName());
            ((TextView) courseItemView.findViewById(R.id.tv_course_difficulty)).setText(course.getDifficulty());
            ((TextView) courseItemView.findViewById(R.id.tv_course_distance)).setText(course.getDistance());
            ((TextView) courseItemView.findViewById(R.id.tv_course_description)).setText(course.getDescription());

            // "상세 가이드 보기" 버튼 설정
            Button btnOpenDetail = courseItemView.findViewById(R.id.btn_open_map); // ID 재사용
            btnOpenDetail.setText("상세 가이드 보기");
            btnOpenDetail.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_baseline_search_24, 0, 0, 0); // 아이콘 변경 필요시 수정
            btnOpenDetail.setOnClickListener(v -> showDetailModal(course));

            // 경유지 텍스트 뷰 (start/end)는 레이아웃에 있다면 그대로 둠
            TextView tvStart = courseItemView.findViewById(R.id.tv_start_point);
            if(tvStart != null) tvStart.setText(course.getStartPoint());
            TextView tvEnd = courseItemView.findViewById(R.id.tv_end_point);
            if(tvEnd != null) tvEnd.setText(course.getEndPoint());

            // 난이도 스타일 설정 (생략 - 이전과 동일)

            courseList.addView(courseItemView);
        }
        resultContainer.addView(courseList);
    }

    private void showDetailModal(CourseRecommendation course) {
        tvDetailTitle.setText(course.getName());
        tvDetailDistance.setText(course.getDistance());
        tvDetailDifficulty.setText(course.getDifficulty());
        tvDetailDesc.setText(course.getDescription());

        // 경로 화살표 처리
        String path = course.getCoursePath().replace("->", " → ");
        tvDetailPath.setText(path);

        tvGuideWarmup.setText(course.getDetailedGuide().getWarmup());
        tvGuideMain.setText(course.getDetailedGuide().getMain());
        tvGuideCooldown.setText(course.getDetailedGuide().getCooldown());

        StringBuilder prosBuilder = new StringBuilder();
        for(String pro : course.getPros()) {
            prosBuilder.append("• ").append(pro).append("\n");
        }
        tvDetailPros.setText(prosBuilder.toString().trim());

        tvDetailTips.setText(course.getTips());

        detailOverlayContainer.setVisibility(View.VISIBLE);
    }
}