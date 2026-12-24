
# Build stage
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

RUN groupadd --system --gid 10001 ai-ehp \
    && useradd --system --uid 10001 --gid ai-ehp --no-create-home --shell /usr/sbin/nologin ai-ehp \
    && mkdir -p /var/lib/ai-ehp/private-medical-documents \
    && chown 10001:10001 /var/lib/ai-ehp/private-medical-documents \
    && chmod 0700 /var/lib/ai-ehp/private-medical-documents \
    && chmod 0755 /tmp

ENV AI_EHP_DOCUMENT_STORAGE_PATH=/var/lib/ai-ehp/private-medical-documents

EXPOSE 8080

USER 10001:10001

ENTRYPOINT ["java", "-XX:-UsePerfData", "-Djava.io.tmpdir=/var/lib/ai-ehp/private-medical-documents", "-jar", "app.jar"]