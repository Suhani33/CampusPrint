FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app
COPY backend/pom.xml .
RUN mvn dependency:go-offline -B
COPY backend/src ./src
RUN mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/campusprint-1.0.0.jar app.jar
RUN mkdir -p /var/campusprint/uploads
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
