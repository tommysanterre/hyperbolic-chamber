FROM node:24-alpine
WORKDIR /app
COPY receiver.mjs workout.mjs compose.yaml ./
USER node
CMD ["node", "receiver.mjs"]
