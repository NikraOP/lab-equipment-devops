FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY Main.java .
RUN javac -encoding UTF-8 -d /out Main.java

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /out/ classes/
ENV PORT=8080 JAVA_TOOL_OPTIONS="-Xms16m -Xmx96m -XX:ActiveProcessorCount=2"
EXPOSE 8080
CMD ["java", "-cp", "/app/classes", "Main"]
