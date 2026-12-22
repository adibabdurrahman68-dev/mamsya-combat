FROM node:20-alpine

WORKDIR /app

COPY package.json ./
COPY server.mjs matchSimulation.mjs fighterData.mjs ./

RUN addgroup -S mamsya && adduser -S mamsya -G mamsya
USER mamsya

ENV NODE_ENV=production
ENV PORT=8080

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1:${PORT}/health || exit 1

CMD ["node", "server.mjs"]
