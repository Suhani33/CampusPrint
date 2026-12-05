# CampusPrint – Test Cases & Verification Matrix

| ID | Module | Test Scenario | Expected Result | Type |
|---|---|---|---|---|
| TC-01 | Registration | Register with `@gmail.com` | Rejected; domain restriction message shown | Automated + UI |
| TC-02 | Registration & OTP | Register with `@campus.edu`, verify 6-digit OTP | Account created & verified only after OTP check; welcome email sent | Automated + UI |
| TC-03 | OTP Expiry / Resend | Attempt expired/wrong OTP or resend within 60s | Rejected with clear error and cooldown countdown | Automated |
| TC-04 | Auth Isolation | Student attempts `/admin/dashboard` | `403 Forbidden` / Access Denied | Automated |
| TC-05 | Document Upload | Upload valid PDF (3 pages) + PNG image | PDFBox detects 3 pages; Image = 1 page; invalid `.exe` rejected | Automated + UI |
| TC-06 | Price Calculation | B&W/Color, Single/Double, A4/A3, Spiral/Stapling, custom range `1-3, 5` | Exact itemized breakdown & line total computed dynamically | Automated + UI |
| TC-07 | Payment & Idempotency | Pay via QR / Sandbox; retry payment on paid order | First payment succeeds + generates `TXN-...` & 6-char pickup code; second blocked | Automated + UI |
| TC-08 | FIFO Queue | Order 1 submitted before Order 2; Admin starts Order 1 | Order 1 is `#1`, Order 2 is `#2`; once Order 1 starts printing, Order 2 becomes `#1` | Automated + UI |
| TC-09 | IDOR Security | Student B requests Student A's order or document preview | `403 Forbidden` (`UnauthorizedAccessException`) | Automated |
| TC-10 | Pickup Verification | Admin enters wrong pickup code vs exact pickup code | Wrong code rejected; exact code transitions order to `COLLECTED` | Automated + UI |
