FROM caddy:2-alpine
RUN apk upgrade --no-cache
COPY Caddyfile /etc/caddy/Caddyfile
COPY frontend/*.html frontend/*.svg /srv/
COPY frontend/assets/ /srv/assets/
EXPOSE 80 443
