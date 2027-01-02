# Annadaan – Food Donation & NGO Matching Platform

Annadaan is a full-stack food donation platform that connects food donors with nearby verified NGOs, helping reduce food wastage and make surplus food accessible to communities in need.

The platform provides a structured way for donors to share available food and for verified NGOs to discover, accept, and manage donations based on their location. It also includes secure authentication, donation tracking, and automated email and SMS notifications to help NGOs respond to nearby donation opportunities.

**Live Demo:** [Annadaan – Try the Application](https://annadaan-ruby.vercel.app/)

**GitHub Repository:** [vsk2004/Annadaan](https://github.com/vsk2004/Annadaan)

---

## Key Features

- **Role-Based Access:** Separate experiences for donors and NGOs, secured using JWT authentication and role-based authorization.
- **Food Donation Management:** Donors can create, view, and cancel their available donations.
- **Nearby Donation Discovery:** Verified NGOs can discover available food donations within a selected 5 km or 10 km radius.
- **Donation Tracking:** NGOs can accept donations and update their delivery status.
- **Automated Email Alerts:** Nearby eligible NGOs receive email notifications when a new donation is posted.
- **SMS Notifications:** Optional SMS alerts through Twilio or a mock provider.
- **Notification Preferences:** NGOs can manage their email and SMS notification preferences.
- **Secure Password Recovery:** Single-use password reset links that expire after 30 minutes.
- **Location-Based Matching:** Haversine formula with a native SQL query to calculate distances between NGOs and donations.

---

## Architecture

The application follows a frontend-backend architecture. The React frontend communicates with REST APIs exposed by the Spring Boot backend. The backend handles authentication, business logic, donation management, database operations, location-based matching, and notification processing.

```mermaid
flowchart TB
    U["Users<br/>Donors and NGOs"]

    subgraph FE["Frontend – React 18 + Vite"]
        UI["User Interface<br/>Dashboards and Donation Management"]
        API["API Client"]
    end

    subgraph BE["Backend – Spring Boot 3.2.5"]
        AUTH["Authentication & Authorization<br/>JWT + Spring Security"]
        CTRL["REST Controllers"]
        SERVICE["Business Services"]
        MATCH["Location-Based Matching<br/>Haversine Formula"]
        EVENT["Donation Events & Listeners"]
    end

    DB[("MySQL Database")]

    subgraph NOTIFY["Notification Services"]
        EMAIL["Email Notifications<br/>Gmail SMTP"]
        SMS["SMS Notifications<br/>Twilio / Mock"]
    end

    U --> UI
    UI --> API
    API <-->|"REST API / JSON"| CTRL
    CTRL --> AUTH
    CTRL --> SERVICE
    SERVICE --> MATCH
    SERVICE <--> DB
    SERVICE --> EVENT
    EVENT --> EMAIL
    EVENT --> SMS
```

### Donation Workflow

```mermaid
flowchart TD
    A["Donor creates a food donation"] --> B["Donation saved as AVAILABLE"]
    B --> C["Nearby eligible NGOs are identified"]
    C --> D["Email and SMS alerts are dispatched"]
    D --> E["NGO views nearby donations"]
    E --> F["NGO accepts a donation"]
    F --> G["Donation pickup"]
    G --> H["NGO marks donation as delivered"]
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite |
| Backend | Java 17, Spring Boot 3.2.5 |
| Database | MySQL |
| Authentication | Spring Security, JWT (JJWT), BCrypt |
| Data Access | Spring Data JPA, Hibernate |
| API | REST APIs |
| Distance Calculation | Haversine Formula (Native SQL) |
| Email Notifications | JavaMailSender, Gmail SMTP |
| SMS Notifications | Twilio / Mock Provider |
| API Testing | Postman |

---

## My Contribution

**Backend Development**

My primary contribution to Annadaan was backend development using Java and Spring Boot.

- Developed backend functionality for authentication and role-based access control using Spring Security and JWT.
- Worked on REST APIs for donor and NGO operations, including donation creation, acceptance, cancellation, and delivery tracking.
- Implemented database operations using Spring Data JPA, Hibernate, and MySQL.
- Worked on location-based donation discovery using the Haversine formula in native SQL queries.
- Implemented automated email and SMS notification workflows for nearby eligible NGOs.
- Worked on secure password recovery using expiring, single-use reset tokens.

---

## Prerequisites

Make sure the following tools are installed:

- **Java 17 or later**
- **Maven**
- **Node.js 18 or later**
- **npm**
- **MySQL 8 or later**

---

## Getting Started

Follow these steps to run Annadaan locally.

### 1. Clone the Repository

```bash
git clone https://github.com/vsk2004/Annadaan.git
cd Annadaan
```

### 2. Database Setup

Start your MySQL server and create the database:

```sql
CREATE DATABASE food_donation_db;
```

### 3. Backend Setup

Navigate to the backend directory:

```bash
cd backend
```

Copy the example environment file:

**PowerShell:**
```powershell
Copy-Item .env.example .env
```

Update the environment variables with your local database credentials and a strong JWT secret.

For example, in PowerShell:

```powershell
$env:DB_PASSWORD="your_password"
$env:JWT_SECRET="your_256_bit_secret"
```

Run the Spring Boot application:

```bash
mvn spring-boot:run
```

Backend URL:

`http://localhost:8080`

### 4. Frontend Setup

Open another terminal from the project root and navigate to the frontend directory:

```bash
cd frontend
```

Install the dependencies:

```bash
npm install
```

Start the development server:

```bash
npm run dev
```

Frontend URL:

`http://localhost:5173`

The frontend and backend should now be running locally.

---

## API Endpoints

The following are the main API endpoints exposed by the backend.

### Authentication – `/api/auth`

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/register` | Public | Register donor or NGO |
| POST | `/login` | Public | Login and receive JWT |
| GET | `/me` | JWT | Get current user profile |

### Donor – `/api/donor`

Requires `ROLE_DONOR`.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/donations` | Create a donation (multipart) |
| GET | `/donations` | Get my donations |
| GET | `/stats` | Get donor dashboard statistics |
| PATCH | `/donations/{id}/cancel` | Cancel an available donation |

### NGO – `/api/ngo`

Requires `ROLE_NGO` and verified NGO status.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/donations/nearby?radiusKm=5` | Find nearby available donations |
| POST | `/donations/{id}/accept` | Accept a donation |
| PATCH | `/donations/{id}/delivered` | Mark a donation as delivered |
| GET | `/donations` | Get accepted donations |
| GET | `/stats` | Get NGO dashboard statistics |
| GET | `/notification-preferences` | Get email and SMS preferences |
| PUT | `/notification-preferences` | Update notification preferences |
| GET | `/sms-notifications` | View SMS notification logs |
| GET | `/email-notifications` | View email notification logs |

---

## Automated Email & SMS Notifications

Annadaan includes automated email and SMS notifications to alert eligible nearby NGOs when a donor creates a new food donation.

### Notification Workflow

1. A donor submits a food donation.
2. The donation is saved with the status `AVAILABLE`.
3. After the database transaction commits, a `DonationCreatedEvent` is published.
4. Asynchronous notification listeners process the event.
5. Eligible nearby NGOs are identified based on their location and notification preferences.
6. Email and SMS notifications are dispatched through the configured providers.

### Email Notifications

- Uses Spring's `JavaMailSender` with Gmail SMTP.
- Identifies eligible nearby NGOs using location-based matching.
- Respects NGO email notification preferences.
- Uses notification logs to prevent duplicate deliveries.
- Sends HTML and plain-text notification emails with claim links.

### SMS Notifications

- Supports Twilio for SMS delivery.
- Includes a mock provider for local development.
- Respects NGO SMS notification preferences.
- Excludes inactive, unverified, or ineligible NGOs from notification delivery.
- Uses notification logs to help prevent duplicate deliveries.

Notification failures do not affect the availability of a saved donation.

### SMS Environment Variables

| Variable | Default | Description |
|---|---|---|
| `SMS_ENABLED` | `false` | Enable or disable SMS dispatch |
| `SMS_PROVIDER` | `mock` | SMS provider: `mock` or `twilio` |
| `TWILIO_ACCOUNT_SID` | Empty | Twilio Account SID |
| `TWILIO_AUTH_TOKEN` | Empty | Twilio authentication token |
| `TWILIO_FROM_NUMBER` | Empty | Twilio SMS-enabled phone number |
| `TWILIO_MESSAGING_SERVICE_SID` | Empty | Optional Twilio Messaging Service SID |
| `APP_BASE_URL` | `http://localhost:5173` | Frontend URL used in SMS links |
| `APP_SMS_NOTIFICATION_RADIUS_KM` | `10.0` | Maximum matching radius for SMS alerts |

### Local SMS Testing

For local development, use the mock provider:

```properties
SMS_ENABLED=true
SMS_PROVIDER=mock
```

1. Start the backend and frontend.
2. Create a donation using a donor account.
3. Check the backend console logs for simulated SMS notifications.
4. Verify that eligible nearby NGOs are identified.

Mock mode does not send real SMS messages or incur SMS charges.

### Twilio Configuration

To enable real SMS delivery:

1. Create an account at [Twilio](https://www.twilio.com).
2. Obtain your Account SID and Auth Token from the Twilio Console.
3. Configure an SMS-enabled phone number.
4. Add the required credentials to your backend environment configuration.

Example:

```properties
SMS_ENABLED=true
SMS_PROVIDER=twilio
TWILIO_ACCOUNT_SID=ACXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX
TWILIO_AUTH_TOKEN=your_auth_token_here
TWILIO_FROM_NUMBER=+12025550123
```

Keep all credentials private and never commit them to GitHub.

---

## Password Reset Email Configuration

Annadaan supports secure password recovery using single-use reset links that expire after 30 minutes.

The backend uses Gmail SMTP through Spring's `JavaMailSender`.

Configure the following environment variables:

| Variable | Description |
|---|---|
| `MAIL_HOST` | SMTP host (default: `smtp.gmail.com`) |
| `MAIL_PORT` | SMTP port (default: `587`) |
| `MAIL_USERNAME` | Gmail address |
| `MAIL_PASSWORD` | Gmail App Password |
| `MAIL_FROM` | Sender email address |
| `FRONTEND_URL` | Frontend origin used in reset links |

For local testing:

1. Enable 2-Step Verification on your Google account.
2. Generate a Gmail App Password.
3. Configure the mail variables in your backend environment.
4. Set `FRONTEND_URL` to `http://localhost:5173`.
5. Request a password reset for a registered email address.
6. Open the reset link within 30 minutes and set a new password.
7. Verify that the same reset link cannot be used again.

For production deployment, configure valid SMTP credentials and the public frontend URL in your hosting provider's environment settings.

---

## Security Features

- Passwords are hashed using BCrypt with strength 10.
- JWT-based authentication with a configurable 24-hour token expiry.
- Role-based access control for donor and NGO operations.
- User identity is obtained from the Spring Security context rather than trusting user identity from request bodies.
- CORS is restricted through the `CORS_ORIGINS` environment variable.
- Public admin registration is blocked.
- NGOs must be verified before accepting donations.
- Allowed donation search radius values are validated server-side (5 km or 10 km).
- Password reset tokens are single-use and expire after 30 minutes.

---

## Distance Calculation

Annadaan uses the **Haversine formula** to calculate the geographical distance between an NGO and a food donation.

The distance calculation is performed using a native MySQL query:

```sql
6371 * ACOS(
  COS(RADIANS(ngoLat)) * COS(RADIANS(pickup_latitude))
  * COS(RADIANS(pickup_longitude) - RADIANS(ngoLng))
  + SIN(RADIANS(ngoLat)) * SIN(RADIANS(pickup_latitude))
)
```

The result is used to identify available donations within the selected radius.

Only donations that are:

- In `AVAILABLE` status
- Within the selected radius
- Associated with a future pickup deadline

are returned in the nearby donation results.

---

## Deployment Configuration

The frontend and backend can be deployed as separate services.

### Frontend

For a deployed frontend, configure:

```properties
VITE_API_URL=https://<backend-service>.onrender.com/api
```

Set this variable at frontend build time to point to your deployed backend API.

### Backend

Configure the following environment variables in your backend hosting service:

- `MAIL_HOST`
- `MAIL_PORT`
- `MAIL_USERNAME`
- `MAIL_PASSWORD`
- `MAIL_FROM`
- `FRONTEND_URL`
- `CORS_ORIGINS`
- `JWT_SECRET`
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `DB_DRIVER`
- `HIBERNATE_DIALECT`

For production, use a persistent external MySQL-compatible database. Do not rely on an ephemeral hosting filesystem for persistent application data.

---

## Project Structure

```text
Annadaan/
├── backend/
│   ├── src/main/java/com/fooddonation/backend/
│   │   ├── config/
│   │   ├── controller/
│   │   ├── dto/
│   │   ├── entity/
│   │   ├── repository/
│   │   ├── security/
│   │   └── service/
│   ├── .env.example
│   └── pom.xml
│
└── frontend/
    ├── src/
    │   ├── api/
    │   ├── components/
    │   ├── context/
    │   └── pages/
    └── index.html
```

---

## Future Improvements

Potential areas for future enhancement include:

- More advanced donation analytics and reporting.
- Improved notification and delivery tracking.
- Further enhancements to the user experience.

---

## Author

**Shiva Kumar**

B.Tech – Computer Science and Engineering

GitHub: [vsk2004](https://github.com/vsk2004)

LinkedIn: [Shiva Kumar](https://www.linkedin.com/in/shiva-kumar-947256294/)

---

**Annadaan – Reducing Food Waste, Supporting Communities.**
