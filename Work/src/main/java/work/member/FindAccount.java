package work.member;

import java.io.IOException;
import java.io.PrintWriter;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import work.util.DBConn;

@WebServlet("/FindAccount")
public class FindAccount extends HttpServlet {
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json; charset=UTF-8");
        PrintWriter out = response.getWriter();

        String mode  = request.getParameter("mode"); // "findId" 또는 "findPw"
        String name  = request.getParameter("name");
        String phone = request.getParameter("phone");
        String id    = request.getParameter("id");

        try (Connection conn = DBConn.getConnection()) {
            if (conn == null) {
                out.print("{\"status\":\"error\", \"message\":\"DB 연결 실패\"}");
                return;
            }

            // 1. 아이디 찾기
            if ("findId".equals(mode)) {
                String sql = "SELECT mem_id FROM tb_member WHERE mem_name = ? AND mem_phone = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, name);
                    pstmt.setString(2, phone);
                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            out.print("{\"status\":\"success\", \"userId\":\"" + rs.getString(1) + "\"}");
                        } else {
                            out.print("{\"status\":\"fail\", \"message\":\"일치하는 정보가 없습니다.\"}");
                        }
                    }
                }

            // 2. 비밀번호 재설정 (임시 비번 발급)
            } else if ("findPw".equals(mode)) {
                String sql = "SELECT count(*) FROM tb_member WHERE mem_id = ? AND mem_phone = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, id);
                    pstmt.setString(2, phone);
                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            String tempPw      = UUID.randomUUID().toString().substring(0, 6);
                            String encryptedPw = encryptSHA256(tempPw);

                            String updateSql = "UPDATE tb_member SET mem_pw = ? WHERE mem_id = ?";
                            try (PreparedStatement pstmtUpdate = conn.prepareStatement(updateSql)) {
                                pstmtUpdate.setString(1, encryptedPw);
                                pstmtUpdate.setString(2, id);
                                pstmtUpdate.executeUpdate();
                            }
                            out.print("{\"status\":\"success\", \"tempPassword\":\"" + tempPw + "\"}");
                        } else {
                            out.print("{\"status\":\"fail\", \"message\":\"정보가 일치하지 않습니다.\"}");
                        }
                    }
                }
            } else {
                out.print("{\"status\":\"fail\", \"message\":\"잘못된 요청입니다.\"}");
            }

        } catch (Exception e) {
            e.printStackTrace();
            out.print("{\"status\":\"error\", \"message\":\"서버 오류가 발생했습니다.\"}");
        }
    }

    private String encryptSHA256(String str) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(str.getBytes("UTF-8"));
            byte[] byteData = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : byteData) sb.append(Integer.toString((b & 0xff) + 0x100, 16).substring(1));
            return sb.toString();
        } catch (Exception e) { return str; }
    }
}