# CampusPrint Production Deployment Guide

## 1. Prerequisites
- Linux Server / College VM (Ubuntu 22.04+ or Windows Server) with **Java 21+**
- **MySQL 8.0+** (or Docker + Docker Compose)
- Official SMTP Relay / Google Workspace App Password for college email OTPs
- Optional: **Nginx** reverse proxy with Let's Encrypt HTTPS for college domain (`https://print.college.edu`)

## 2. Database Setup (MySQL 8)
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed.sql
```
Create a dedicated least-privilege MySQL user:
```sql
CREATE USER 'campusprint_user'@'localhost' IDENTIFIED BY 'STRONG_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON campusprint.* TO 'campusprint_user'@'localhost';
FLUSH PRIVILEGES;
```
> **Security Note:** Log in as `admin@campus.edu` (`Admin@123`) immediately after first boot and update the admin password in production.

## 3. Build & Run Production JAR
```bash
cd backend
./mvnw clean package -DskipTests
```
Copy `.env.example` to `.env`, configure production values, and launch:
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_HOST=localhost
export DB_NAME=campusprint
export DB_USER=campusprint_user
export DB_PASSWORD=STRONG_PASSWORD
export CAMPUSPRINT_MAIL_ENABLED=true
export SMTP_HOST=smtp.gmail.com
export SMTP_PORT=587
export SMTP_USERNAME=printshop@college.edu
export SMTP_PASSWORD=your_app_password
export CAMPUSPRINT_ALLOWED_DOMAINS=college.edu
export CAMPUSPRINT_UPLOAD_DIR=/var/campusprint/uploads

java -jar target/campusprint-1.0.0.jar
```

## 4. Docker Compose Deployment (Recommended)
```bash
docker compose up -d --build
```
Access the app at `http://<server-ip>:8080` across the campus Wi-Fi / LAN.

## 5. Reverse Proxy (Nginx + HTTPS)
```nginx
server {
    listen 80;
    server_name print.college.edu;

    client_max_body_size 100M;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```
Run `certbot --nginx -d print.college.edu` to enable SSL.

## 6. Database Backup & Recovery
Schedule a daily cron backup:
```bash
0 2 * * * mysqldump -u campusprint_user -p'STRONG_PASSWORD' campusprint | gzip > /var/backups/campusprint_$(date +\%F).sql.gz
```
Restore from backup:
```bash
gunzip < /var/backups/campusprint_2026-12-05.sql.gz | mysql -u campusprint_user -p campusprint
```
