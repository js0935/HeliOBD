FROM node:20-alpine

WORKDIR /app

COPY package.json server.js store.js validation.js ./

ENV PORT=3000
ENV TODO_DATA_FILE=/data/todos.json

VOLUME ["/data"]
EXPOSE 3000

CMD ["node", "server.js"]
