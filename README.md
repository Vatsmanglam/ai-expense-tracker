# FinWise AI — Expense & Financial Insights Tracker

Full-stack AI personal finance & expense tracker built with **Java 17+ / Spring Boot 4**, **PostgreSQL 17**, **Google Gemini 2.5 Flash**, and **React + Vite + Tailwind CSS + Recharts**.

## Features
- **JWT Authentication & Profile Income**: Register, login, update monthly income & profile.
- **Expense Management + CSV Import**: Full CRUD, search, category/month filters, pagination, and bulk bank statement CSV import with auto-categorization.
- **Category Budgets**: Per-category monthly limits with live spend tracking and over-budget alerts.
- **Recurring Bills**: Weekly/Monthly/Yearly bill tracking, Pause/Resume toggle, 1-click Pay Now, and daily `@Scheduled` auto-logging.
- **Gemini AI Suite** (with automatic smart fallback when no API key is configured):
  - **Natural Language Expense Entry**: e.g. `"Swiggy se biryani 420 rs paid via UPI"`
  - **Receipt Image Scanner (Gemini Vision)**: Upload PNG/JPG/WEBP receipt images to extract and save transactions
  - **AI Monthly Insights**: Anomaly detection, budget alerts, and savings tips persisted in PostgreSQL
  - **Conversational AI Financial Chat**: Grounded Q&A over your actual transactions, budgets, and bills

## Local Setup & Run
1. Add your Gemini key to `backend/src/main/resources/application-local.yml` (gitignored):
   ```yaml
   app:
     ai:
       gemini:
         api-key: YOUR_GEMINI_API_KEY
   ```
2. Run everything locally on **http://localhost:8085** (PostgreSQL 17 on port `5433` + React production build + Spring Boot):
   ```powershell
   .\start-local.ps1
   ```
3. To stop the local PostgreSQL cluster:
   ```powershell
   .\stop-local.ps1
   ```
