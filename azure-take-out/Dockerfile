# 在仓库根目录执行 docker build -f azure-take-out/Dockerfile -t azure-server .
# ===================== 构建阶段 ===========================
FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build/azure-take-out
# 将源码以及构建要用的初始图片复制到构建阶段的目录中，
COPY azure-take-out/ ./
COPY assets/initImage/*.jpg /build/assets/initImage/
# 用 Maven 打包项目，使用本地缓存加速构建，跳过测试阶段
RUN --mount=type=cache,target=/root/.m2/repository \
    mvn -B -ntp -pl azure-server -am -DskipTests package


# ===================== 运行阶段 ===========================
FROM docker.io/library/eclipse-temurin:21-jre
WORKDIR /app

# 环境变量：时区为上海，Spring Boot 使用 docker 配置文件
ENV SPRING_PROFILES_ACTIVE=docker \
    TZ=Asia/Shanghai

# 创建上传目录，并设置权限为非 root 用户
RUN mkdir /app/uploads && chown 10001:10001 /app/uploads

# 将构建阶段的 jar 包复制到运行阶段的目录中
COPY --from=build /build/azure-take-out/azure-server/target/azure-server-*.jar /app/app.jar

# 指定后续执行指令的用户为非 root 用户，避免权限问题
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
