package com.expense.servlet;

import com.expense.dao.DatabaseConnection;
import com.expense.model.User;
import com.google.gson.Gson;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

public class AnalyticsServlet extends HttpServlet {
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");
        if (user == null) {
            response.setStatus(401);
            return;
        }

        Map<String, Object> responseData = new HashMap<>();

        try (Connection conn = DatabaseConnection.getConnection()) {
            String monthParam = request.getParameter("month");
            String yearParam = request.getParameter("year");

            if (monthParam != null && yearParam != null) {
                // Fetch Historical Data
                int month = Integer.parseInt(monthParam);
                int year = Integer.parseInt(yearParam);

                java.time.LocalDate start = java.time.LocalDate.of(year, month, 1);
                java.time.LocalDate end = start.plusMonths(1);

                Map<String, Double> historyData = getExpensesForRange(conn, user.getRoomId(), start, end);
                responseData.put("historyData", historyData);
            } else {
                // Default: Current & Previous Month
                java.time.LocalDate now = java.time.LocalDate.now();
                java.time.LocalDate startCurrent = now.withDayOfMonth(1);
                java.time.LocalDate endCurrent = now.plusMonths(1).withDayOfMonth(1);

                Map<String, Double> currentMonthData = getExpensesForRange(conn, user.getRoomId(), startCurrent,
                        endCurrent);
                responseData.put("currentMonth", currentMonthData);
                responseData.put("currentMonthName",
                        now.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH));

                java.time.LocalDate prev = now.minusMonths(1);
                java.time.LocalDate startPrev = prev.withDayOfMonth(1);
                java.time.LocalDate endPrev = startCurrent;

                Map<String, Double> prevMonthData = getExpensesForRange(conn, user.getRoomId(), startPrev, endPrev);
                responseData.put("previousMonth", prevMonthData);
                responseData.put("previousMonthName",
                        prev.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH));
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(500);
            return;
        }

        response.setContentType("application/json");
        PrintWriter out = response.getWriter();
        out.print(new Gson().toJson(responseData));
    }

    private Map<String, Double> getExpensesForRange(Connection conn, int roomId, java.time.LocalDate startDate,
            java.time.LocalDate endDate) throws java.sql.SQLException {
        Map<String, Double> categoryTotals = new HashMap<>();
        String sql = "SELECT category, SUM(amount) as total FROM expenses WHERE room_id = ? AND date >= ? AND date < ? GROUP BY category";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, roomId);
            pstmt.setDate(2, java.sql.Date.valueOf(startDate));
            pstmt.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    categoryTotals.put(rs.getString("category"), rs.getDouble("total"));
                }
            }
        }
        return categoryTotals;
    }
}