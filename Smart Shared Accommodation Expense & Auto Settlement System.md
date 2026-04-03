# TITLE PAGE
**SMART SHARED EXPENSE MANAGER (BLOCKSPLIT)**  
Project Report submitted in partial fulfillment of the requirements for the award of the degree of Master of Computer Applications (MCA)

## PAGE 2: BONAFIDE CERTIFICATE
Use college-provided format.

## PAGE 3: ACKNOWLEDGEMENT
Use college-provided format.

## PAGE 4: INTERNSHIP CERTIFICATE
Use college-provided format.

## PAGE 5: PLAGIARISM CERTIFICATE
Attach institution-approved plagiarism report.

## PAGE 6: TABLE OF CONTENTS
Prepare from the headings below.

## PAGE 7: ABSTRACT
Smart Shared Expense Manager (BlockSplit) is a web-based system developed to manage shared accommodation expenses in a transparent and structured manner. The application supports room-based collaboration where users join using a room invite code and perform expense operations based on role. The Admin records expenses and members can view, track, and settle dues.  

The system addresses common issues in manual split management such as inaccurate calculations, missing records, and settlement confusion. It provides equal and custom split rules, monthly expense tracking, dashboard analytics, settlement recommendation, and expense-level comments. The implementation uses Java Servlet architecture with DAO pattern, PostgreSQL database, and a responsive frontend using HTML, CSS, JavaScript, and Bootstrap.  

Expense processing is transaction-safe. During expense entry, the application updates balances for all room members based on split logic. Settlement data is generated from balances using creditor-debtor matching logic. Analytics modules provide category-wise doughnut visualizations for current, previous, and user-selected historical months.  

Testing validates authentication flow, role-based restrictions, split calculations, balance updates, and settlement approvals. The system improves financial transparency and reduces disputes among shared room members. Future enhancement scope includes secure password hashing, notification integration, digital payment API integration, and mobile app support.

## PAGE 8: LIST OF TABLES
Add in final document (sample):
1. Hardware and Software Requirements  
2. Database Tables and Fields  
3. Test Cases and Results

## PAGE 9: LIST OF FIGURES
Add in final document (sample):
1. System Architecture  
2. Use Case Diagram  
3. ER Diagram  
4. Activity Diagram  
5. UI Screenshots

---

# CHAPTER 1 INTRODUCTION
## 1.1 Introduction
BlockSplit is a shared accommodation expense management system that enables users in a room to record expenses, split costs, monitor balances, and complete settlements through a single platform.

## 1.2 Background of the Study
In shared living, manual tracking through notebooks or chat messages causes errors and conflicts. There is a need for a reliable digital system that records transactions and computes individual liabilities fairly.

## 1.3 Statement of Objectives
1. To provide room-based authentication and controlled access.  
2. To support equal and custom expense splitting.  
3. To auto-maintain user balances after each expense.  
4. To generate settlement plans and payment approval flow.  
5. To provide analytics and history for expense categories.

## 1.4 Scope of the Project
The system covers shared room expense entry, category tracking, split rules, settlement, comments, dashboard summaries, and analytics within a single room context.

# CHAPTER 2 LITERATURE SURVEY (OPTIONAL)
## 2.1 Existing Practices
Most users rely on spreadsheets or messaging apps for expense tracking, which do not provide robust role control or automated settlement.

## 2.2 Gap Identification
Existing simple tools often miss room-level access isolation, custom split handling, approval workflow, and integrated analytics.

## 2.3 Proposed Improvement
BlockSplit combines room-scoped access, dynamic split logic, and real-time settlement insights in one application.

# CHAPTER 3 SOFTWARE REQUIREMENT ANALYSIS
## 3.1 Hardware Specification
1. Processor: Intel i3 or above  
2. RAM: 4 GB minimum (8 GB recommended)  
3. Storage: 2 GB free space  
4. Network: Internet required for hosted PostgreSQL access

## 3.2 Software Specification
1. OS: Windows 10/11  
2. JDK: Java 17  
3. Build Tool: Maven  
4. Server: Jetty (Maven plugin) / Tomcat 10+  
5. Database: PostgreSQL (Supabase)  
6. Browser: Chrome/Edge/Firefox latest versions

## 3.3 About the Software and Its Features
1. User registration/login with room invite code.  
2. Role-based access (Admin and Member).  
3. Expense entry with category, type, split mode.  
4. Custom split by amount/ratio.  
5. Auto-balance update and settlement suggestions.  
6. Payment approval flow by Admin.  
7. Expense comments and activity log.  
8. Monthly analytics by category.

# CHAPTER 4 SYSTEM ANALYSIS
## 4.1 Requirement Specification
Functional requirements include user authentication, expense CRUD flow (add/list), split computation, settlement processing, analytics retrieval, and comments.

## 4.2 Characteristics of Existing System
Manual methods are error-prone, non-auditable, and difficult to reconcile at month-end.

## 4.3 Feasibility Study
### 4.3.1 Technical Feasibility
The stack (Java Servlet + PostgreSQL + Bootstrap) is stable and easy to deploy in college lab environments.

### 4.3.2 Economic Feasibility
Uses open-source tooling and hosted/free-tier database options.

### 4.3.3 Operational Feasibility
Simple web interface, low user training needed, supports daily usage by roommates.

## 4.4 Software Requirement Specification
Main modules: Authentication, Dashboard, Expense Management, Settlement, Analytics, Comments, and Activity Logging.

# CHAPTER 5 SYSTEM DESIGN
## 5.1 System Architecture
Three-tier architecture:
1. Presentation Layer: HTML/CSS/JS/Bootstrap pages  
2. Application Layer: Java Servlets + DAO classes  
3. Data Layer: PostgreSQL tables (`rooms`, `users`, `expenses`, `balances`, etc.)

## 5.2 Context Diagram
External entity: Room User (Admin/Member)  
System: BlockSplit  
Outputs: dashboard stats, dues, analytics, comments.

## 5.3 Use Case Diagram
Actors:
1. Admin: login, add expense, view settlement plan, approve payment.  
2. Member: login, view dues, view analytics, add comments.

## 5.4 Activity Diagram
Key flows:
1. Login and session creation.  
2. Add expense -> split compute -> balance update.  
3. Settlement fetch -> dues display -> payment approval.

## 5.5 ER Diagram / Class Diagram
Core entities:
1. Room  
2. User  
3. Expense  
4. Balance  
5. Comment  
6. ActivityLog  
7. Category

## 5.6 Database Design
Tables in schema:
1. `rooms`  
2. `users`  
3. `expenses`  
4. `balances`  
5. `comments` (used in codebase)  
6. `activity_logs` (used in codebase)  
7. `categories` (used in codebase)

## 5.7 User Interface Design
Screens:
1. Login/Register page (`index.html`)  
2. Dashboard (`dashboard.html`)  
3. Expenses (`expenses.html`)  
4. Settlement (`settlement.html`)  
5. Analytics (`analytics.html`)  
6. Help (`help.html`)

# CHAPTER 6 SYSTEM IMPLEMENTATION
## 6.1 Modules Description
1. `LoginServlet` and `RegisterServlet` for authentication and onboarding.  
2. `ExpenseServlet` for adding/listing expenses and category/member payloads.  
3. `SettlementServlet` for dues generation, details, and payment approval.  
4. `DashboardServlet` for room and summary metrics.  
5. `AnalyticsServlet` for monthly category totals.  
6. `CommentServlet` for discussion on expenses.

## 6.2 Validation Checks
1. Session validation on protected endpoints.  
2. Role validation: only Admin can add expense or approve payment.  
3. Split consistency check in frontend for custom split totals.  
4. Transaction rollback in DAO on failure.

# CHAPTER 7 TESTING
## 7.1 Test Cases
1. Valid login with registered user.  
2. Invalid login redirects with error.  
3. Expense entry by Admin succeeds and updates balances.  
4. Expense entry by Member blocked (403).  
5. Custom split sum mismatch rejected.  
6. Settlement approval updates balances.  
7. Analytics API returns current and previous month data.

## 7.2 Unit Testing
DAO and servlet-level behavior validated through controlled request flows and DB checks.

## 7.3 Integrated Testing
End-to-end validation done across login -> expense -> dashboard -> settlement -> analytics.

# CHAPTER 8 RESULT AND CONCLUSION
## 8.1 Results
The system successfully performs room-based expense tracking, split computation, balance maintenance, and settlement recommendation. It reduces manual reconciliation effort and improves transparency among members.

## 8.2 Future Enhancements
1. Password hashing and stronger security controls.  
2. Email/SMS/notification integration.  
3. UPI/payment gateway integration with transaction verification.  
4. Native mobile app.  
5. Exportable monthly statements in PDF/Excel.

# CHAPTER 9 APPENDICES
## Appendix 1 Plagiarism Certificate
Attach final report.

## Appendix 2 Screenshots
Add screenshots of all major pages and flows.

## Appendix 3 Sample Coding
Attach key files:
1. `src/main/java/com/expense/servlet/ExpenseServlet.java`  
2. `src/main/java/com/expense/servlet/SettlementServlet.java`  
3. `src/main/java/com/expense/dao/ExpenseDAO.java`

## Appendix 4 User Documentation
### i) Installation Instructions
1. Install JDK 17 and Maven.  
2. Configure PostgreSQL/Supabase schema.  
3. Update DB credentials securely.  
4. Run `mvn clean package` and deploy WAR.  
5. Access `http://localhost:8080/SharedExpenseManager`.

### ii) README
1. Register with valid room code.  
2. Login and navigate dashboard.  
3. Admin adds expenses.  
4. Members view dues and settle.  
5. Admin approves payments in settlement module.

## Appendix 5 Glossary
1. DAO: Data Access Object  
2. RBAC: Role-Based Access Control  
3. SRS: Software Requirement Specification  
4. ER Diagram: Entity Relationship Diagram

## Appendix 6 Journal Paper Published
Add if applicable.

## Appendix 7 Conference Certificate
Add if applicable.

# CHAPTER 10 BIBLIOGRAPHY
1. Oracle. *Java Platform, Standard Edition Documentation*.  
2. Jakarta EE. *Servlet Specification*.  
3. PostgreSQL Global Development Group. *PostgreSQL Documentation*.  
4. Bootstrap Team. *Bootstrap Documentation*.  
5. Chart.js Contributors. *Chart.js Documentation*.

---

## FORMATTING CHECKLIST (AS PER HANDOUT)
1. Font: Times New Roman; body 12, headings 14, subheadings 13.  
2. Margins: Left 4 cm, Right 2 cm, Top/Bottom 3 cm.  
3. Line spacing: 1.5.  
4. Page numbers:  
Roman lowercase for prelim pages (vi, vii, viii...).  
Arabic numbers (1,2,3...) from Chapter 1 onward.  
5. Minimum report length: 60 pages.  
6. No underline and no colon in headings/subheadings.
