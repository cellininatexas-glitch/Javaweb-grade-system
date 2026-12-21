# 阶段一：在 Maven + JDK 21 镜像中构建，不把测试跳过带入运行镜像
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# 阶段二：仅保留 JRE 运行环境，使用非 root 用户
FROM eclipse-temurin:21-jre
ENV TZ=Asia/Shanghai \
    SPRING_PROFILES_ACTIVE=docker \
    SERVER_PORT=8080
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && ln -snf /usr/share/zoneinfo/$TZ /etc/localtime \
    && echo $TZ > /etc/timezone \
    && groupadd --system app \
    && useradd --system --gid app --home-dir /app --create-home app
WORKDIR /app
COPY --from=build /build/target/grade-system.jar /app/app.jar
RUN mkdir -p /app/uploads && chown -R app:app /app
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
