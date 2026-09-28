# The pairing server. Built from source here rather than from an uploaded jar,
# so the image that runs is the one this commit describes.
#
# The build context is the repository root: the Kotlin message classes are
# generated from contract/smartrccar/v1/rc.proto and never hand-written.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY contract/smartrccar contract/smartrccar
COPY gateway/gradle gateway/gradle
COPY gateway/gradlew gateway/settings.gradle.kts gateway/build.gradle.kts gateway/
COPY gateway/src gateway/src
WORKDIR /src/gateway
RUN ./gradlew --no-daemon --console=plain bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
# bootJar leaves a -plain jar behind, which nobody can run.
COPY --from=build /src/gateway/build/libs/*.jar /tmp/libs/
RUN find /tmp/libs -name '*.jar' ! -name '*-plain.jar' -exec mv {} /app/gateway.jar \; \
    && rm -rf /tmp/libs
RUN useradd --system --create-home --uid 10001 rc && chown -R rc:rc /app
USER rc

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/gateway.jar"]
