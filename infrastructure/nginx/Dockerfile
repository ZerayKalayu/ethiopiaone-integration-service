FROM nginx:1.27-alpine

# Remove default config
RUN rm /etc/nginx/conf.d/default.conf

COPY nginx.conf /etc/nginx/nginx.conf

# Placeholder for React build — replace with actual build in CI/CD
RUN mkdir -p /usr/share/nginx/html
COPY html/ /usr/share/nginx/html/

EXPOSE 80
HEALTHCHECK --interval=10s --timeout=5s --retries=5 \
    CMD wget --spider -q http://localhost/health || exit 1