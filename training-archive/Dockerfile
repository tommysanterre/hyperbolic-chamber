FROM node:26-alpine
WORKDIR /app
COPY receiver.mjs workout.mjs compose.yaml ./
USER node
CMD ["node", "receiver.mjs"]
