FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY frontend/*.html frontend/*.svg /srv/
COPY frontend/assets/ /srv/assets/
EXPOSE 80 443
