# 在仓库根目录执行 docker build -t admin-frontend ./admin-frontend
FROM docker.io/library/node:24-bookworm-slim AS build
WORKDIR /app

# 依赖清单未变时复用安装层。
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npm run build

FROM docker.io/library/nginx:stable-alpine
# Nginx 启动时将后端地址填入配置模板。
ENV BACKEND_ADDR=backend:8080
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/ /usr/share/nginx/html/
EXPOSE 80
