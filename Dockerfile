# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Copy Maven wrapper, POM, and application source
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B package -DskipTests

FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

# Run as non-root user for container security
RUN groupadd --system athleteos && useradd --system --gid athleteos --home /app athleteos

COPY --from=build --chown=athleteos:athleteos /app/target/athleteos-0.0.1-SNAPSHOT.jar /app/app.jar

USER athleteos

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
ENV PORT=8081
EXPOSE 8081

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT} -jar /app/app.jar"]
