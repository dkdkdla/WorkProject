package com.example.work;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/**
 * [코드 설계 설명]
 * 1. 데이터 매핑 최적화: 서버에서 내려주는 DB 고유 번호(idx)를 HistoryItem에 포함하여 수정/삭제 시 정확한 대상을 식별합니다.
 * 2. AppConfig 통합: 모든 URL을 AppConfig 상수를 사용하여 관리함으로써 하드코딩된 IP 잔해를 제거했습니다.
 * 3. 생명주기 관리: onResume에서 목록을 갱신하여 수정 화면에서 돌아왔을 때 변경 사항이 즉시 반영되도록 설계했습니다.
 */
public class AdminHistoryActivity extends AppCompatActivity {

    private ListView listView;
    private Spinner spnEmployee;
    private Button btnStartDate, btnEndDate, btnSearch;
    private ArrayList<HistoryItem> items = new ArrayList<>();
    private ArrayList<Employee> employeeList = new ArrayList<>();
    private HistoryAdapter adapter;

    private boolean isInitialLoad = true;
    private String storeId;
    private String selectedMemId = "ALL";
    private String selectedStartDate = "";
    private String selectedEndDate = "";

    // 🚨 수정 포인트: AppConfig 기반 서블릿 경로 설정
    private final String listUrl = AppConfig.BASE_URL + "AdminHistory"; // 기록 조회 서블릿
    private final String employeeUrl = AppConfig.API_ADMIN_MEMBER_LIST; // 직원 목록 서블릿

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_history);

        // 1. 뷰 초기화
        initView();

        // 2. 데이터 수신
        storeId = getIntent().getStringExtra("storeId");

        // 3. 어댑터 연결
        adapter = new HistoryAdapter();
        listView.setAdapter(adapter);

        // 날짜 기본값: 이번 달 1일 ~ 오늘
        Calendar cal = Calendar.getInstance();
        selectedEndDate   = String.format(Locale.KOREA, "%d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)+1, cal.get(Calendar.DAY_OF_MONTH));
        cal.set(Calendar.DAY_OF_MONTH, 1);
        selectedStartDate = String.format(Locale.KOREA, "%d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)+1, 1);
        btnStartDate.setText(selectedStartDate);
        btnEndDate.setText(selectedEndDate);

        // 4. 직원 목록 로드 (스피너 구성)
        new Thread(this::loadEmployees).start();

        // 5. 이벤트 리스너 설정
        setupListeners();
    }

    private void initView() {
        listView = findViewById(R.id.lvAdminHistory);
        spnEmployee = findViewById(R.id.spnEmployee);
        btnStartDate = findViewById(R.id.btnStartDate);
        btnEndDate = findViewById(R.id.btnEndDate);
        btnSearch = findViewById(R.id.btnSearch);
    }

    private void setupListeners() {
        // 날짜 선택 버튼
        btnStartDate.setOnClickListener(v -> showDatePicker(true));
        btnEndDate.setOnClickListener(v -> showDatePicker(false));

        // 검색 버튼
        btnSearch.setOnClickListener(v -> new Thread(this::loadHistory).start());

        // 기록 수동 추가 버튼 (가정)
        Button btnAddRecord = findViewById(R.id.btnAddRecord);
        if (btnAddRecord != null) {
            btnAddRecord.setOnClickListener(v -> {
                Intent intent = new Intent(AdminHistoryActivity.this, AdminAddActivity.class);
                intent.putExtra("storeId", storeId);
                startActivity(intent);
            });
        }

        // 리스트 아이템 클릭 (수정 화면으로 이동)
        // 🚨 한 행에 출근/퇴근 기록이 합쳐져 있으므로, 출근 기록이 있으면 출근을,
        //    없으면 퇴근 기록을 수정 대상으로 연다. (AdminEditActivity는 기록 1건 단위로 동작)
        listView.setOnItemClickListener((parent, view, position, id) -> {
            HistoryItem item = items.get(position);
            boolean hasIn = item.inIdx != null && !item.inIdx.isEmpty();
            boolean hasOut = item.outIdx != null && !item.outIdx.isEmpty();
            if (!hasIn && !hasOut) return;

            Intent intent = new Intent(AdminHistoryActivity.this, AdminEditActivity.class);
            intent.putExtra("memId", item.memId);
            intent.putExtra("memName", item.name);
            intent.putExtra("date", item.date);

            if (hasIn) {
                intent.putExtra("idx", item.inIdx);
                intent.putExtra("type", "출근");
                intent.putExtra("time", item.inTime);
            } else {
                intent.putExtra("idx", item.outIdx);
                intent.putExtra("type", "퇴근");
                intent.putExtra("time", item.outTime);
            }

            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 수정 후 돌아왔을 때 목록 최신화
        if (storeId != null && !isInitialLoad) {
            new Thread(this::loadHistory).start();
        }
    }

    private void loadEmployees() {
        try {
            employeeList.clear();
            employeeList.add(new Employee("ALL", "전체 직원"));

            URL url = new URL(employeeUrl + "?storeId=" + storeId);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);

                JSONObject json = new JSONObject(sb.toString());
                if (json.has("members")) {
                    JSONArray array = json.getJSONArray("members");
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        employeeList.add(new Employee(obj.getString("id"), obj.getString("name")));
                    }
                }

                runOnUiThread(() -> {
                    String[] names = new String[employeeList.size()];
                    for (int i = 0; i < employeeList.size(); i++) names[i] = employeeList.get(i).name;

                    ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names);
                    spnEmployee.setAdapter(spinnerAdapter);

                    spnEmployee.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                        @Override
                        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                            selectedMemId = employeeList.get(position).id;
                        }
                        @Override public void onNothingSelected(AdapterView<?> parent) {}
                    });

                    if (isInitialLoad) {
                        new Thread(this::loadHistory).start();
                        isInitialLoad = false;
                    }
                });
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void showDatePicker(boolean isStartDate) {
        Calendar c = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            String date = String.format(Locale.KOREA, "%d-%02d-%02d", year, month + 1, dayOfMonth);
            if (isStartDate) {
                selectedStartDate = date;
                btnStartDate.setText(date);
            } else {
                selectedEndDate = date;
                btnEndDate.setText(date);
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private void loadHistory() {
        try {
            items.clear();
            String memIdParam = "ALL".equals(selectedMemId) ? "" : selectedMemId;
            String params = "?storeId=" + storeId + "&searchMemId=" + memIdParam + "&startDate=" + selectedStartDate + "&endDate=" + selectedEndDate + "&isApp=true";
            URL url = new URL(listUrl + params);
            android.util.Log.d("AdminHistory", "요청 URL: " + url.toString());

            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            int responseCode = conn.getResponseCode();
            android.util.Log.d("AdminHistory", "응답 코드: " + responseCode);

            if (responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);

                String responseBody = sb.toString();
                android.util.Log.d("AdminHistory", "응답 본문: " + responseBody);

                JSONObject json = new JSONObject(responseBody);
                if (json.has("data")) {
                    // 🚨 JSP(admin_attendance.jsp)와 동일하게 "날짜 + 직원" 기준으로
                    //    출근/퇴근 기록을 하나의 행으로 합쳐서 보여준다.
                    java.util.LinkedHashMap<String, HistoryItem> grouped = new java.util.LinkedHashMap<>();
                    JSONArray data = json.getJSONArray("data");
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject obj = data.getJSONObject(i);
                        String idx = obj.optString("idx", "0");
                        String memId = obj.optString("mem_id", "");
                        String name = obj.optString("name", "");
                        String type = obj.optString("type", "");
                        String fullTime = obj.optString("time", "");

                        if (fullTime.length() < 16) continue; // "yyyy-MM-dd HH:mm" 형식 미만이면 스킵

                        String date = fullTime.substring(0, 10);
                        String timeOnly = fullTime.substring(11, 16);
                        String key = date + "_" + memId;

                        HistoryItem item = grouped.get(key);
                        if (item == null) {
                            item = new HistoryItem(memId, name, date);
                            grouped.put(key, item);
                        }

                        if ("출근".equals(type) || "IN".equals(type)) {
                            item.inIdx = idx;
                            item.inTime = timeOnly;
                            item.inFullTime = fullTime;
                        } else {
                            item.outIdx = idx;
                            item.outTime = timeOnly;
                            item.outFullTime = fullTime;
                        }
                        item.recalcWorkHours();
                    }
                    items.addAll(grouped.values());
                } else {
                    android.util.Log.w("AdminHistory", "data 키 없음. 전체 응답: " + responseBody);
                }
                runOnUiThread(() -> {
                    adapter.notifyDataSetChanged();
                    if (items.isEmpty()) Toast.makeText(this, "조회된 기록이 없습니다.", Toast.LENGTH_SHORT).show();
                });
            } else {
                android.util.Log.e("AdminHistory", "HTTP 오류: " + responseCode);
                runOnUiThread(() -> Toast.makeText(this, "서버 오류: " + responseCode, Toast.LENGTH_SHORT).show());
            }
        } catch (Exception e) {
            android.util.Log.e("AdminHistory", "예외 발생", e);
            runOnUiThread(() -> Toast.makeText(this, "통신 오류: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    // 데이터 모델 클래스
    static class Employee {
        String id, name;
        Employee(String id, String name) { this.id = id; this.name = name; }
    }

    static class HistoryItem {
        String memId, name, date;
        String inIdx = "", outIdx = "";
        String inTime = "-", outTime = "-";
        String inFullTime = "", outFullTime = "";
        String workHours = "-";

        HistoryItem(String memId, String name, String date) {
            this.memId = memId; this.name = name; this.date = date;
        }

        // 출근/퇴근 시간이 모두 있으면 근무시간 계산 (JSP와 동일한 로직)
        void recalcWorkHours() {
            if ("-".equals(inTime) || "-".equals(outTime)) {
                workHours = "-";
                return;
            }
            try {
                String[] inParts = inTime.split(":");
                String[] outParts = outTime.split(":");
                int startMin = Integer.parseInt(inParts[0]) * 60 + Integer.parseInt(inParts[1]);
                int endMin = Integer.parseInt(outParts[0]) * 60 + Integer.parseInt(outParts[1]);
                long mins = endMin - startMin;
                if (mins < 0) mins += 1440; // 자정 넘김 처리
                workHours = String.format(Locale.KOREA, "%dh %dm", mins / 60, mins % 60);
            } catch (Exception e) {
                workHours = "-";
            }
        }
    }

    // 내부 어댑터 클래스
    class HistoryAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) convertView = getLayoutInflater().inflate(R.layout.item_admin_history, parent, false);
            HistoryItem item = items.get(position);

            TextView tvName = convertView.findViewById(R.id.tvAdminItemName);
            TextView tvDate = convertView.findViewById(R.id.tvAdminItemDate);
            TextView tvIn = convertView.findViewById(R.id.tvAdminItemIn);
            TextView tvOut = convertView.findViewById(R.id.tvAdminItemOut);
            TextView tvWorkHours = convertView.findViewById(R.id.tvAdminItemWorkHours);

            tvName.setText(item.name);
            tvDate.setText(item.date);
            tvWorkHours.setText(item.workHours);

            // 출근/퇴근 중 기록이 없는 쪽은 뱃지를 숨긴다 (JSP의 "-" 처리와 동일한 취지)
            if (!"-".equals(item.inTime)) {
                tvIn.setVisibility(View.VISIBLE);
                tvIn.setText(item.inTime + " 출근");
            } else {
                tvIn.setVisibility(View.GONE);
            }

            if (!"-".equals(item.outTime)) {
                tvOut.setVisibility(View.VISIBLE);
                tvOut.setText(item.outTime + " 퇴근");
            } else {
                tvOut.setVisibility(View.GONE);
            }

            return convertView;
        }
    }
}