# List server

A tiny server that keeps your channel list in one JSON file so every device on your home network can share it.
It runs on anything with Python 3 (for example a Raspberry Pi) and needs no extra packages.

## Run

```bash
python3 library_server.py
```

It listens on port `8787` and stores the list in `library.json` next to the script. Set `PORT` or `LIBRARY_FILE` to change either.

In the app, open **Ajustes** and enter the server address (for example `192.168.1.7`). The app then:

- downloads the list when it starts (only if it changed since the last download) and when you press **Descargar ahora**;
- uploads your current list when you press **Subir mi lista al servidor**.

If the server cannot be reached, the app leaves your list untouched.

You can also create or edit `library.json` by hand. Use the file produced by **Exportar JSON** as the template.

## Start at boot (systemd)

Create `/etc/systemd/system/kmp-list.service`:

```ini
[Unit]
Description=KMP Acestream list server
After=network-online.target
Wants=network-online.target

[Service]
ExecStart=/usr/bin/python3 /home/pi/kmp-list/library_server.py
WorkingDirectory=/home/pi/kmp-list
Restart=on-failure
User=pi

[Install]
WantedBy=multi-user.target
```

Then run `sudo systemctl enable --now kmp-list`.

## Security

There is no authentication or encryption. Anyone on your network can read or replace the list, so do not expose the port to the internet.
