FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY common/ common/
COPY services/reservations/Main.java Main.java
RUN javac -encoding UTF-8 -d /out common/*.java Main.java

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /out/ classes/
COPY lib/postgresql-42.7.15.jar postgresql.jar
ENV PORT=8080 JAVA_TOOL_OPTIONS="-Xms16m -Xmx128m -XX:ActiveProcessorCount=2"
EXPOSE 8080
CMD ["java", "-cp", "/app/classes:/app/postgresql.jar", "Main"]
