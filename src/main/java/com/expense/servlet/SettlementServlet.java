package com.expense.servlet;

import com.expense.dao.DatabaseConnection;
import com.expense.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Servlet responsible for calculating and displaying settlement suggestions.
 */
public class SettlementServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        User currentUser = (User) session.getAttribute("user");
        int roomId = currentUser.getRoomId();
        String role = currentUser.getRole();

        // Check for 'details' action
        String action = request.getParameter("action");
        if ("details".equals(action)) {
            int otherUserId = Integer.parseInt(request.getParameter("otherUserId"));
            Integer filterPayerId = null;
            if (request.getParameter("payerId") != null) {
                filterPayerId = Integer.parseInt(request.getParameter("payerId"));
            } else if ("Admin".equalsIgnoreCase(role)) {
                // Admin viewing details without explicit payerId: filter to expenses paid by
                // admin
                filterPayerId = currentUser.getId();
            }

            Double targetAmount = null;
            if (request.getParameter("amount") != null) {
                try {
                    targetAmount = Double.parseDouble(request.getParameter("amount"));
                } catch (NumberFormatException e) {
                    // ignore
                }
            }

            List<Map<String, Object>> details;

            // Admin logic for viewing specific pair
            if ("Admin".equalsIgnoreCase(role) && request.getParameter("debtorId") != null
                    && request.getParameter("creditorId") != null) {
                int dId = Integer.parseInt(request.getParameter("debtorId"));
                int cId = Integer.parseInt(request.getParameter("creditorId"));
                // If payerId is passed (likely Creditor), use it
                details = getSettlementDetails(dId, cId, roomId, filterPayerId, targetAmount);
            } else {
                // Member logic (or Admin viewing their own interaction)
                details = getSettlementDetails(currentUser.getId(), otherUserId, roomId, filterPayerId, targetAmount);
            }

            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().print(new com.google.gson.Gson().toJson(details));
            return;
        }

        // Load current balances for the room
        Map<Integer, BalanceInfo> balances = loadRoomBalances(roomId);

        // Prepare response data based on role
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("role", role);
        responseData.put("myId", currentUser.getId());
        responseData.put("myBalance", balances.getOrDefault(currentUser.getId(),
                new BalanceInfo(currentUser.getId(), currentUser.getUsername(), 0.0)).balance);

        if ("Admin".equalsIgnoreCase(role)) {
            // Owner sees detailed list of who owes money and who is owed
            // CALCULATE DUES *BEFORE* GENERATING SETTLEMENTS (which modifies balances)
            List<Map<String, Object>> dues = new ArrayList<>();
            for (BalanceInfo info : balances.values()) {
                if (info.balance < -0.01) { // Owes money
                    Map<String, Object> due = new HashMap<>();
                    due.put("userId", info.userId);
                    due.put("username", info.username);
                    due.put("amount", Math.abs(info.balance));
                    dues.add(due);
                }
            }
            responseData.put("dues", dues);

            // Clone balances for settlement calculation to avoid side effects if needed,
            // or just generate settlements now that we have captured the dues.
            // Since generateSettlements logic mutates the objects, and we don't need them
            // after this, it is fine to call it now.
            // However, to be safe and clean, let's deep copy or reload if we needed them
            // again.
            // But here, we just need 'settlements' list.

            // To ensure generateSettlements starts with correct state (it does, as we
            // haven't touched them yet)
            List<Settlement> settlements = generateSettlements(balances);
            responseData.put("allSettlements", settlements);

        } else {
            // Member sees what they owe
            // For members, we need the settlements list to see specific instructions
            // generateSettlements MUTATES balances, so we must be careful if we used
            // balances.get(...) after this.
            // We already grabbed 'myBalance' at the top.

            List<Settlement> settlements = generateSettlements(balances);

            List<Settlement> myDues = new ArrayList<>();
            for (Settlement s : settlements) {
                if (s.debtorId == currentUser.getId()) {
                    myDues.add(s);
                }
            }
            responseData.put("myDues", myDues);
        }

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().print(new com.google.gson.Gson().toJson(responseData));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        User currentUser = (User) session.getAttribute("user");
        if (!"Admin".equalsIgnoreCase(currentUser.getRole())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("approve_payment".equals(action)) {
            int payerId = Integer.parseInt(request.getParameter("payerId"));
            double amount = Double.parseDouble(request.getParameter("amount"));
            int roomId = currentUser.getRoomId();

            try (Connection conn = DatabaseConnection.getConnection()) {
                // Deduct from payer (increase balance from negative towards zero)
                // Actually, if they PAY, their balance increases (becomes less negative)
                updateUserBalance(conn, payerId, roomId, amount);

                // Deduct from owner (decrease balance from positive towards zero)
                updateUserBalance(conn, currentUser.getId(), roomId, -amount);

                // Log Activity
                com.expense.dao.ActivityLogDAO activityDAO = new com.expense.dao.ActivityLogDAO();
                com.expense.model.ActivityLog log = new com.expense.model.ActivityLog();
                log.setUserId(currentUser.getId());
                log.setAction("APPROVED_PAYMENT"); // or SETTLED?
                log.setDetails("Approved payment of ₹" + amount); // Should probably include payer name but we only have
                                                                  // ID here easily
                activityDAO.logActivity(log);

                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().print("Payment approved");
            } catch (SQLException e) {
                e.printStackTrace();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            }
        }
    }

    private void updateUserBalance(Connection conn, int userId, int roomId, double delta) throws SQLException {
        String sql = "UPDATE balances SET balance = balance + ? WHERE user_id = ? AND room_id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setDouble(1, delta);
            pstmt.setInt(2, userId);
            pstmt.setInt(3, roomId);
            pstmt.executeUpdate();
        }
    }

    /**
     * Loads balances for all users in the given room.
     */
    private Map<Integer, BalanceInfo> loadRoomBalances(int roomId) {
        Map<Integer, BalanceInfo> balances = new HashMap<>();
        String sql = "SELECT b.user_id, u.username, b.balance FROM balances b JOIN users u ON b.user_id = u.id WHERE b.room_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, roomId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                int userId = rs.getInt("user_id");
                String username = rs.getString("username");
                double balance = rs.getDouble("balance");
                if (Math.abs(balance) < 0.01) {
                    balance = 0.0;
                }
                balances.put(userId, new BalanceInfo(userId, username, balance));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return balances;
    }

    private List<Settlement> generateSettlements(Map<Integer, BalanceInfo> balances) {
        List<Settlement> results = new ArrayList<>();
        List<BalanceInfo> creditors = new ArrayList<>();
        List<BalanceInfo> debtors = new ArrayList<>();

        for (BalanceInfo info : balances.values()) {
            if (info.balance > 0.01)
                creditors.add(info);
            else if (info.balance < -0.01)
                debtors.add(info);
        }

        creditors.sort(Comparator.comparingDouble(b -> -b.balance));
        debtors.sort(Comparator.comparingDouble(b -> b.balance));

        int c = 0, d = 0;
        // Simplified settlement: greedy matching
        // In reality, we might want to preserve object references, but here we just
        // create DTOs
        // Deep copy balances to not affect original map if needed, but here it's fine

        // This logic is just for display "who should pay whom".
        // Actual payment happens via doPost which adjusts balances directly.

        while (c < creditors.size() && d < debtors.size()) {
            BalanceInfo creditor = creditors.get(c);
            BalanceInfo debtor = debtors.get(d);

            double creditLeft = creditor.balance; // Using the object's field which we will mutate
            double debtLeft = -debtor.balance;

            if (creditLeft <= 0.001 || debtLeft <= 0.001)
                break;

            double amount = Math.min(creditLeft, debtLeft);

            results.add(new Settlement(debtor.userId, debtor.username, creditor.userId, creditor.username, amount));

            creditor.balance -= amount;
            debtor.balance += amount;

            if (creditor.balance <= 0.001)
                c++;
            if (-debtor.balance <= 0.001)
                d++;
        }
        return results;
    }

    private List<Map<String, Object>> getSettlementDetails(int userId1, int userId2, int roomId, Integer filterPayerId,
            Double targetAmount) {
        List<Map<String, Object>> details = new ArrayList<>();

        // 1. Get Room Size for Equal Split Calculation
        int roomSize = 0;
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE room_id = ?")) {
            pstmt.setInt(1, roomId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next())
                roomSize = rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
            return details; // Fail safe
        }
        if (roomSize == 0)
            roomSize = 1; // Avoid divide by zero

        // 2. Fetch Expenses (Payer = Creditor)
        StringBuilder sqlBuilder = new StringBuilder();
        sqlBuilder.append(
                "SELECT e.date, e.description, e.amount, e.payer_id, u.username as payer_name, e.split_type, e.split_details ")
                .append("FROM expenses e ")
                .append("JOIN users u ON e.payer_id = u.id ")
                .append("WHERE e.room_id = ? ");

        if (filterPayerId != null) {
            sqlBuilder.append("AND e.payer_id = ? ");
        } else {
            sqlBuilder.append("AND (e.payer_id = ? OR e.payer_id = ?) ");
        }

        sqlBuilder.append("ORDER BY e.date DESC LIMIT 50"); // Fetch enough to cover debt

        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sqlBuilder.toString())) {

            int paramIndex = 1;
            pstmt.setInt(paramIndex++, roomId);

            if (filterPayerId != null) {
                pstmt.setInt(paramIndex++, filterPayerId);
            } else {
                pstmt.setInt(paramIndex++, userId1);
                pstmt.setInt(paramIndex++, userId2);
            }

            ResultSet rs = pstmt.executeQuery();
            double accumulatedShare = 0.0;

            while (rs.next()) {
                // If we have met the target, stop.
                // We use a small buffer for float precision
                if (targetAmount != null && accumulatedShare >= targetAmount - 0.01) {
                    break;
                }

                int payerId = rs.getInt("payer_id");
                String splitType = rs.getString("split_type");
                String splitDetails = rs.getString("split_details");
                double totalAmount = rs.getDouble("amount");

                // Identify the Debtor (Me)
                int myId = (payerId == userId1) ? userId2 : userId1; // distinct from payer

                double myShare = 0.0;
                boolean relevant = false;

                if ("Equal".equalsIgnoreCase(splitType)) {
                    // Assuming I am in the room, my share is Total / RoomSize
                    myShare = totalAmount / roomSize;
                    relevant = true;
                } else if ("Custom".equalsIgnoreCase(splitType) && splitDetails != null) {
                    // Parse JSON for my ID
                    // Simple string check is not precise for Amount extraction but ok for existence
                    // Ideally use a JSON parser, but for now we fallback to checking if I am in it.
                    // If we want exact amount, we need to parse.
                    // Let's rely on approximate 'relevant' check for display,
                    // BUT for accurate "Stop" logic, we need the amount.
                    // For now, let's assume if it's Custom, we show it, but maybe full amount adds
                    // to accumulation?
                    // No, that's wrong.
                    // Let's try to parse the JSON manually or loosely.
                    // Format: {"1":100.0,"2":50.0}
                    // Search for distinct key
                    try {
                        String key = "\"" + myId + "\":";
                        int idx = splitDetails.indexOf(key);
                        if (idx != -1) {
                            int start = idx + key.length();
                            int end = splitDetails.indexOf(",", start);
                            if (end == -1)
                                end = splitDetails.indexOf("}", start);
                            String valStr = splitDetails.substring(start, end);
                            myShare = Double.parseDouble(valStr);
                            relevant = true;
                        }
                    } catch (Exception e) {
                        // ignore parse error
                    }
                }

                if (relevant) {
                    accumulatedShare += myShare;

                    Map<String, Object> map = new HashMap<>();
                    map.put("date", rs.getDate("date").toString());
                    map.put("description", rs.getString("description"));
                    map.put("amount", totalAmount); // Show full amount of expense
                    map.put("myShare", myShare); // Optional: show my share
                    map.put("payerName", rs.getString("payer_name"));
                    map.put("type", splitType);
                    details.add(map);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return details;
    }

    private static class BalanceInfo {
        int userId;
        String username;
        double balance;

        BalanceInfo(int userId, String username, double balance) {
            this.userId = userId;
            this.username = username;
            this.balance = balance;
        }
    }

    @SuppressWarnings("unused")
    private static class Settlement {
        int debtorId;
        String debtorName;
        int creditorId;
        String creditorName;
        double amount;

        Settlement(int debtorId, String debtorName, int creditorId, String creditorName, double amount) {
            this.debtorId = debtorId;
            this.debtorName = debtorName;
            this.creditorId = creditorId;
            this.creditorName = creditorName;
            this.amount = amount;
        }
    }
}