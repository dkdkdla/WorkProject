# albapass

아르바이트 근태와 급여를 QR 출퇴근으로 기록하고 자동 정산하는 시스템입니다. 웹(JSP/Servlet)과 Android 앱으로 구성된 개인 프로젝트이며 현재 개발 중입니다.

여러 아르바이트를 하며 급여를 수기로 기록하다 근무 기록이 서로 맞지 않는 일을 겪은 것이 계기입니다.

## 주요 기능

- QR 코드 출퇴근 기록
- 야간·휴일 배율을 반영한 급여 자동 계산 (평일 주간 x1.0, 평일 야간 x1.5, 휴일 주간 x1.5, 휴일 야간 x2.0, 22시 기준)
- 매장 가입, 매장별 직원과 역할 관리
- 관리자 근태 조회, 통계, 엑셀 다운로드
- 회원가입, 로그인, 아이디/비밀번호 찾기 (비밀번호 SHA-256 해시)
- 게시판

## 구성

| 구분 | 내용 |
|---|---|
| Work | JSP/Servlet 웹 서버 (`work.attendance`, `work.board`, `work.member`, `work.store`, `work.dao`, `work.util`) |
| Android/Work | Android 앱. QR 스캔(ZXing), 서버 통신(Volley), 관리자 화면 |
| DB | Microsoft SQL Server |

## 기술 스택

Java, JSP, Servlet, JSTL, SQL Server (JDBC), Tomcat 9, Android (minSdk 24), ZXing, Volley

## 담당

기획, DB 설계, 웹 서버, Android 앱 개발 전체를 단독으로 진행했습니다.
