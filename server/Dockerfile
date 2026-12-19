FROM python:3.12-slim

WORKDIR /app
COPY savesync_server.py /app/savesync_server.py

ENV SAVESYNC_HOST=0.0.0.0 \
    SAVESYNC_PORT=8020 \
    SAVESYNC_DATA_DIR=/data \
    SAVESYNC_TOKEN_FILE=/data/api_token.txt

VOLUME ["/data"]
EXPOSE 8020

CMD ["python3", "/app/savesync_server.py"]
