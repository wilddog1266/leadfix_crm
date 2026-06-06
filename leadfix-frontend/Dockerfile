FROM node:20-alpine AS build
WORKDIR /app

ARG VITE_API_BASE_URL=http://localhost:8080/api
ARG VITE_SHOW_TELEGRAM_DEBUG=false

ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
ENV VITE_SHOW_TELEGRAM_DEBUG=$VITE_SHOW_TELEGRAM_DEBUG

COPY package*.json ./
RUN npm ci

COPY . .
RUN npm run build

FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1/health || exit 1