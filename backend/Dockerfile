FROM maven:3-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY src src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home hisab
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
RUN mkdir logs && chown hisab logs
# Not root, so a break-in can do less
USER hisab
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
