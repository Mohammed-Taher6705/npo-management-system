# One image for the whole system: Spring Boot serves the API and the built React pages.

# 1) build the React pages
FROM node:22-slim AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) build the backend with the pages inside it
FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=frontend /app/dist ./src/main/resources/static
RUN mvn -B package -Dmaven.test.skip=true

# 3) run it
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend /app/target/npo-system-1.0.0.jar app.jar
# the host ends HTTPS in front of the app: use the original address, or the browser's calls are refused as cross-origin
ENV SERVER_FORWARD_HEADERS_STRATEGY=framework
ENV SERVER_SERVLET_SESSION_COOKIE_SECURE=true
# MONGODB_URI is set in the host's dashboard, never in this file
CMD ["sh", "-c", "exec java -XX:MaxRAMPercentage=60 -XX:+UseSerialGC -jar app.jar --server.port=${PORT:-8080}"]
