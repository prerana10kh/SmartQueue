# SmartQueue – Intelligent Virtual Queue Management System

SmartQueue is a clean, beginner-friendly full-stack web application built with **React.js**, **Java 17 + Spring Boot**, **Spring Data JPA**, and **MySQL**.

## Project Structure

```
SmartQueue/
├── backend/       # Spring Boot REST API + JPA + MySQL
├── frontend/      # React.js (Vite) UI
└── database/      # Optional MySQL schema reference script
```

## Core Features
1. **Customer Registration & Token Generation**: Register with name, phone, email (optional), and service type to receive a unique token (`SQ-001`, `SQ-002`, ...) while preventing duplicate active tokens for the same customer.
2. **Virtual Queue**: Live queue board showing currently serving token, people ahead, queue position, and waiting list.
3. **Dynamic Waiting-Time Prediction**: Estimates wait times from average service duration and recalculates automatically whenever the queue or service duration changes.
4. **No-Show Management**: Admin can mark absent customers as `SKIPPED`.
5. **Smart Rejoining**: Skipped customers can rejoin fairly (placed 2 positions behind the current front, up to 2 rejoins per token) while preserving full token history.
6. **Turn Notifications**: Real-time banners when a customer's turn is approaching or currently being served.
7. **Admin Dashboard**: Call next customer, complete or skip tokens, update average service duration, and view waiting/skipped/completed customers.

## Backend Setup & Run

1. Make sure MySQL is running on `localhost:3306`.
2. Update credentials in `backend/src/main/resources/application.properties` if your MySQL username/password is not `root`/`root`.
   - Spring Boot automatically creates `smartqueue_db` and all tables on startup (or you can run `database/schema.sql`).
3. Run the Spring Boot server:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   The API server starts on `http://localhost:8080`.

## Frontend Setup & Run

```bash
cd frontend
npm install
npm run dev
```
The React app starts on `http://localhost:5173` and proxies `/api/*` requests to `http://localhost:8080`.

## Main REST APIs

### Customer & Public Queue (`/api/queue`)
- `POST /api/queue/tokens` – Register customer and generate token
- `GET /api/queue/tokens/{tokenNumber}` – Get live token details
- `GET /api/queue/tokens/by-phone?phone=...` – Look up latest token by phone
- `POST /api/queue/tokens/{tokenNumber}/rejoin` – Smart Rejoin for skipped token
- `GET /api/queue/status` – Get live queue snapshot
- `GET /api/queue/history?tokenNumber=...` – Get token activity history

### Admin (`/api/admin`)
- `GET /api/admin/dashboard` – Get full queue dashboard data
- `POST /api/admin/call-next` – Call next waiting customer
- `POST /api/admin/tokens/{tokenNumber}/complete` – Mark `SERVING` token completed
- `POST /api/admin/tokens/{tokenNumber}/skip` – Mark token absent (`SKIPPED`)
- `PUT /api/admin/settings/service-duration` – Update average service duration & recalculate wait times

