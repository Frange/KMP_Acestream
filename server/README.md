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
- uploads your current list when you press **Subir mi lista al servidor**;
- uploads it again a few seconds after a link's result changes (a green tick when it played, a red cross with the number of failures), so every device sees which links work. This only starts once the device has received the server's list at least once, so a fresh install never overwrites it.

If the server cannot be reached, the app leaves your list untouched.

You can also create or edit `library.json` by hand. Use the file produced by **Exportar JSON** as the template.

## Run inside another Python program

`library_server.py` can be started in a background thread from an existing program, for example a web server that is already launched at boot:

```python
import sys
sys.path.append("/home/pi/zigurat")   # folder that contains the file
import zigurat_server                 # the file, copied or renamed to zigurat_server.py
zigurat_server.start(background=True)
```

`start(background=True)` returns immediately, so the host program keeps running as usual.

## Start at boot (systemd)

Create `/etc/systemd/system/zigurat-list.service`:

```ini
[Unit]
Description=Zigurat Player list server
After=network-online.target
Wants=network-online.target

[Service]
ExecStart=/usr/bin/python3 /home/pi/zigurat-list/library_server.py
WorkingDirectory=/home/pi/zigurat-list
Restart=on-failure
User=pi

[Install]
WantedBy=multi-user.target
```

Then run `sudo systemctl enable --now zigurat-list`.

## Security

There is no authentication or encryption. Anyone on your network can read or replace the list, so do not expose the port to the internet.
