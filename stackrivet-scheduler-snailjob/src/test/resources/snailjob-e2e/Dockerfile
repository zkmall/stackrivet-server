# SnailJob 2.0 server, fixed to run on JDK 21.
#
# The official opensnail/snail-job:2.0.0 image bundles a JDK 17 runtime, but its
# app.jar is compiled for Java 21 (class file major 65) -> the server crashes on
# its own JRE with UnsupportedClassVersionError. We lift the jar onto a JDK 21 base.
FROM opensnail/snail-job:2.0.0 AS src

FROM eclipse-temurin:21-jre
COPY --from=src /snailjob/server/app.jar /snailjob/app.jar
WORKDIR /snailjob
EXPOSE 8080 17888
ENTRYPOINT ["java", "-XX:+UseZGC", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/snailjob/app.jar"]
