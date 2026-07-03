FROM node:22-slim

WORKDIR /app

# NEXT_PUBLIC_* vars are inlined at build time, so they must be set before
# `next build` runs, not just at container start.
ENV NEXT_PUBLIC_API_BASE_URL=http://localhost:8000

COPY frontend/package*.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

EXPOSE 3000
CMD ["npm", "start"]
