# CampusPrint – Smart Campus Printing & Document Management System

**CampusPrint** is a full-stack Java Spring Boot web application that digitizes campus printing workflows—connecting students with the college print shop administrator through verified college email registration, multi-document upload & customization, automatic dynamic pricing, UPI/QR/Sandbox payments, FIFO queue management, live order tracking, and secure pickup verification.

---

## 1. Technology Stack
- **Language:** Java 21+ (compiled & verified on JDK 25)
- **Backend:** Spring Boot 3.4.5, Spring Web, Spring Security 6, Spring Data JPA / Hibernate, Bean Validation, Spring Mail
- **Frontend:** Thymeleaf, HTML5, CSS3, Vanilla JavaScript
- **Database:** MySQL 8 (Production) + H2 MySQL-mode (Zero-setup Dev/Test)
- **Document & QR Libraries:** Apache PDFBox 3, Apache POI 5, ZXing 3.5
- **Build Tool:** Maven (with included Maven Wrapper `mvnw` / `mvnw.cmd`)

---

## 2. Java OOP Architecture Mapping

| OOP Pillar | Implementation in CampusPrint |
|---|---|
| **Encapsulation** | `private` fields with controlled domain methods (`PrintOrder.transitionTo(...)` enforcing `EnumMap` state machine, `PrintOrder.matchesPickupCode(...)`, `EmailOtpVerification.isExpired()`), DTO separation, `AppProperties`. |
| **Inheritance** | `BaseEntity` (`@MappedSuperclass`) -> `AbstractUser` -> `Student` & `Admin`; `AbstractDocumentProcessor` -> `PdfDocumentProcessor`, `OfficeDocumentProcessor`, `ImageDocumentProcessor`; `AbstractPaymentProcessor` -> `UpiPaymentProcessor`, `QrPaymentProcessor`, `SandboxGatewayPaymentProcessor`. |
| **Polymorphism (Overriding)** | `AbstractUser.getRole()` & `getDashboardPath()` overridden by `Student` and `Admin`; `DocumentProcessor.extractMetadata(...)` overridden per file format; `PaymentProcessor.initiatePayment(...)` & `verifyPayment(...)` overridden for UPI, QR, and Sandbox. |
| **Polymorphism (Overloading)** | `PriceCalculationService.calculateDocumentPrice(...)` overloaded for `(DocumentSpecDto, Config)` and explicit parameter signatures; `NotificationService.notify(...)` overloaded for general vs. order-linked alerts. |
| **Abstraction** | `AbstractUser`, `DocumentProcessor`, `PaymentProcessor`, `OtpService`, `EmailSender`. |
| **Collections & Queue** | `FifoOrderQueueService` uses `java.util.Queue` (`ConcurrentLinkedQueue<QueuedOrderDto>`) ordered by `submittedAt` timestamps; `EnumMap` & `EnumSet` govern valid `OrderStatus` transitions. |

---

## 3. Project Folder Structure

```
CampusPrint/
├── backend/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       ├── main/java/com/campusprint/
│       │   ├── config/          # AppProperties, DataSeeder
│       │   ├── controller/      # HomeAndAuthController, StudentController, AdminController, GlobalExceptionHandler
│       │   ├── dto/             # Request/Response DTOs & Records
│       │   ├── exception/       # Domain exceptions
│       │   ├── model/entity/    # BaseEntity, AbstractUser, Student, Admin, PrintOrder, etc.
│       │   ├── model/enums/     # OrderStatus, PaymentStatus, PrintType, etc.
│       │   ├── repository/      # Spring Data JPA repositories
│       │   ├── security/        # Dual-portal SecurityConfig, Principal, UserDetailsServices
│       │   └── service/         # OrderService, PaymentService, FifoOrderQueueService, PriceCalculationService,
│       │                        # NotificationService, document/*, payment/*, impl/*
│       ├── main/resources/
│       │   ├── application.yml, application-dev.yml, application-prod.yml
│       │   ├── static/css/app.css, static/js/new-order.js, static/js/order-tracker.js
│       │   └── templates/       # index, auth/*, student/*, admin/*, fragments/*, error/*
│       └── test/java/com/campusprint/
├── database/
│   ├── schema.sql               # Normalized 11-table MySQL 8 DDL
│   └── seed.sql                 # Initial PrintShop, Price Config & Admin account
├── docs/
│   └── TEST_CASES.md
├── Dockerfile
├── docker-compose.yml
├── DEPLOYMENT.md
└── README.md
```

---

## 4. Quick Start (Local Development)

1. **Run the application** (Windows PowerShell):
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
2. **Open in Browser:**
   - **Landing Page:** `http://localhost:8080`
   - **Student Registration:** `http://localhost:8080/register` (use `@nie.ac.in`, `@campus.edu`, `@college.edu`, or `@university.edu`)
   - **Dev Mailbox (for OTPs without SMTP):** `http://localhost:8080/dev-mailbox`
   - **Admin Login Portal:** `http://localhost:8080/admin/login`
     - Default Admin Email: `admin@campus.edu`
     - Default Password: `Admin@123`

3. **Run Automated Tests:**
   ```powershell
   cd backend
   .\mvnw.cmd test
   ```

For MySQL 8 production deployment, SMTP setup, Nginx SSL, and backups, see [DEPLOYMENT.md](DEPLOYMENT.md).
