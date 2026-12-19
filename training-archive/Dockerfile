FROM node:25-alpine
WORKDIR /app
COPY receiver.mjs workout.mjs compose.yaml ./
USER node
CMD ["node", "receiver.mjs"]
