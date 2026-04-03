package com.expense.servlet;

import com.expense.dao.CommentDAO;
import com.expense.model.Comment;
import com.expense.model.User;
import com.google.gson.Gson;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;

public class CommentServlet extends HttpServlet {
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");
        if (user == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        try {
            int expenseId = Integer.parseInt(request.getParameter("expenseId"));
            String message = request.getParameter("message");

            Comment comment = new Comment();
            comment.setExpenseId(expenseId);
            comment.setUserId(user.getId());
            comment.setMessage(message);

            CommentDAO dao = new CommentDAO();
            dao.addComment(comment);

            response.setStatus(HttpServletResponse.SC_OK);
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("Error: " + e.getMessage());
        }
    }

    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");
        if (user == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        try {
            int expenseId = Integer.parseInt(request.getParameter("expenseId"));
            CommentDAO dao = new CommentDAO();
            List<Comment> comments = dao.getCommentsByExpenseId(expenseId);

            Gson gson = new Gson();
            String json = gson.toJson(comments);

            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(json);
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
