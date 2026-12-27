# One file for both services:
#   docker build --build-arg SERVICE=catalog-service -t catalog-service .
# Docker Compose does this for you.

FROM sapmachine:27-jdk-ubuntu AS build
WORKDIR /workspace

# The parent POMs are not on Maven Central, so build them from GitHub first (fixed commits)
ADD https://github.com/himnay/learning-bom.git#74a004fe7f70201e5f3f374a885b4ca0231e8835 /parents/learning-bom
ADD https://github.com/himnay/super-pom.git#fefc3c2e40c2f1ec8679f92f22e996657b61c0fb /parents/super-pom
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY catalog-service catalog-service
COPY order-service order-service

ARG SERVICE
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    ./mvnw -B -ntp -q -N install -f /parents/learning-bom/pom.xml && \
    ./mvnw -B -ntp -q -N install -f /parents/super-pom/pom.xml && \
    ./mvnw -B -ntp -q -pl "$SERVICE" -am -DskipTests -Dmaven.gitcommitid.skip=true package && \
    java -Djarmode=tools -jar $SERVICE/target/$SERVICE-*.jar extract --layers --destination /layers --application-filename app.jar

FROM sapmachine:27-jre-alpine
RUN adduser -u 10001 -D -H app
WORKDIR /app
# What changes rarely comes first: after a code change only the last layer is new
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
# A number, not a name: Kubernetes checks runAsNonRoot with it
USER 10001
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
