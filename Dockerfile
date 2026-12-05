FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY services/expense-service/ services/expense-service/
COPY services/whatsapp-service/ services/whatsapp-service/
COPY services/pilot/ services/pilot/
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app
RUN apk add --no-cache curl
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM runtime AS expense-service
COPY --from=build /build/services/expense-service/target/expense-service-*-SNAPSHOT.jar /app/app.jar

FROM runtime AS whatsapp-service
COPY --from=build /build/services/whatsapp-service/target/whatsapp-service-*-SNAPSHOT.jar /app/app.jar

FROM runtime AS pilot
ENV JAVA_TOOL_OPTIONS="-Xms32m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1"
COPY --from=build /build/services/pilot/target/bot-financeiro-pilot.jar /app/app.jar
