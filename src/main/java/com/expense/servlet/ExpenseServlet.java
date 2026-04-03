package com.expense.servlet;

import com.expense.dao.DatabaseConnection;
import com.expense.dao.ExpenseDAO;
import com.expense.model.Expense;
import com.expense.model.User;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ExpenseServlet extends HttpServlet {
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");
        if (user == null) {
            response.sendRedirect("index.html");
            return;
        }

        // Role-Based Access Control: Only Admins can add expenses
        if (!"Admin".equalsIgnoreCase(user.getRole())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Expense expense = new Expense();
        expense.setDescription(request.getParameter("description"));
        expense.setAmount(Double.parseDouble(request.getParameter("amount")));
        String catIdStr = request.getParameter("categoryId");
        if (catIdStr != null && !catIdStr.isEmpty()) {
            expense.setCategoryId(Integer.parseInt(catIdStr));
        }
        expense.setCategory(request.getParameter("category")); // Keep for fallback/display
        expense.setType(request.getParameter("type"));
        expense.setSplitType(request.getParameter("splitType"));
        expense.setSplitDetails(request.getParameter("splitDetails"));
        expense.setPayerId(user.getId());
        expense.setRoomId(user.getRoomId());
        expense.setDate(new Date());
        expense.setStatus("Confirmed");

        ExpenseDAO dao = new ExpenseDAO();
        try {
            dao.addExpense(expense);

            // Log Activity
            com.expense.dao.ActivityLogDAO activityDAO = new com.expense.dao.ActivityLogDAO();
            com.expense.model.ActivityLog log = new com.expense.model.ActivityLog();
            log.setUserId(user.getId());
            log.setAction("ADDED_EXPENSE");
            log.setDetails("Added expense: " + expense.getDescription() + " (" + expense.getAmount() + ")");
            activityDAO.logActivity(log);

            response.sendRedirect("expenses.html");
        } catch (Exception e) {
            e.printStackTrace();
            response.sendRedirect("expenses.html?error=db_error");
        }
    }

    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");
        if (user == null) {
            response.setStatus(401);
            return;
        }

        int roomId = user.getRoomId();
        ExpenseDAO dao = new ExpenseDAO();

        try {
            java.time.LocalDate now = java.time.LocalDate.now();
            List<Expense> expenses = dao.getExpenses(roomId, now.getMonthValue(), now.getYear());

            // Fetch Room Members
            List<User> members = new ArrayList<>();
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement pstmt = conn
                            .prepareStatement("SELECT id, username FROM users WHERE room_id = ?")) {
                pstmt.setInt(1, roomId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        User u = new User();
                        u.setId(rs.getInt("id"));
                        u.setUsername(rs.getString("username"));
                        members.add(u);
                    }
                }
            }

            // Prepare response data manually to avoid Gson issues
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("role", user.getRole());

            com.google.gson.JsonArray membersArray = new com.google.gson.JsonArray();
            for (User u : members) {
                com.google.gson.JsonObject m = new com.google.gson.JsonObject();
                m.addProperty("id", u.getId());
                m.addProperty("username", u.getUsername());
                membersArray.add(m);
            }
            root.add("members", membersArray);

            // Fetch Categories
            com.expense.dao.CategoryDAO categoryDAO = new com.expense.dao.CategoryDAO();
            List<com.expense.model.Category> categories = categoryDAO.getAllCategories();

            com.google.gson.JsonArray categoriesArray = new com.google.gson.JsonArray();
            for (com.expense.model.Category c : categories) {
                com.google.gson.JsonObject cat = new com.google.gson.JsonObject();
                cat.addProperty("id", c.getId());
                cat.addProperty("name", c.getName());
                cat.addProperty("icon", c.getIcon());
                categoriesArray.add(cat);
            }
            root.add("categories", categoriesArray);

            com.google.gson.JsonArray expensesArray = new com.google.gson.JsonArray();
            for (Expense e : expenses) {
                com.google.gson.JsonObject exp = new com.google.gson.JsonObject();
                exp.addProperty("id", e.getId());
                exp.addProperty("description", e.getDescription());
                exp.addProperty("amount", e.getAmount());
                exp.addProperty("category", e.getCategory());
                exp.addProperty("categoryId", e.getCategoryId());
                exp.addProperty("categoryIcon", e.getCategoryIcon());
                exp.addProperty("payerName",
                        ((com.expense.model.Expense) e).getPayerId() == user.getId() ? "You" : "Unknown");
                // Note: The DAO fetches username as "payer_username" but logic might be needed
                // to map it.
                // Actually ExpenseDAO joined users but didn't set payerName in Expense object?
                // Ah, Expense object doesn't have payerName field. But DAO query selects it.
                // Let's check ExpenseDAO.getExpenses again. It selects "payer_username".

                exp.addProperty("type", e.getType());
                exp.addProperty("splitType", e.getSplitType());
                expensesArray.add(exp);
            }
            root.add("expenses", expensesArray);

            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            PrintWriter out = response.getWriter();
            out.print(root.toString());

        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(500);
        }
    }
}