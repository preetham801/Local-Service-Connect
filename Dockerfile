FROM eclipse-temurin:25-jdk AS build

WORKDIR /app
COPY src ./src
RUN mkdir -p out && javac -encoding UTF-8 -d out $(find src -name '*.java')

FROM eclipse-temurin:25-jre

WORKDIR /app
COPY --from=build /app/out ./out
COPY frontend ./frontend

ENV PORT=10000
EXPOSE 10000

CMD ["java", "-cp", "out", "com.localservice.Main"]
