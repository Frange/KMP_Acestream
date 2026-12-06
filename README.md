# KMP Acestream

Reproductor de enlaces Ace Stream hecho con Kotlin Multiplatform y Compose Multiplatform para **Android, macOS y Windows**.

## Qué hace

- Reproduce canales a partir de un ID Ace Stream (40 caracteres hexadecimales) o de un enlace `acestream://`.
- Barra de directo con historial: retroceder, avanzar ±10 s y volver al directo.
- Importa canales desde JSON, M3U o texto con enlaces (pegando o desde el portapapeles).
- Grupos de canales: crear, renombrar, borrar, añadir y quitar canales. Favoritos y recientes.
- Volumen hasta el 150 %, pantalla completa, reproductor VLC en escritorio.
- Los enlaces `acestream://` abren la app en Android, macOS y Windows.

## Motor: Outpace

La app no usa el motor oficial de Ace Stream. Incluye **Outpace engine v1.5.1**, un motor de código abierto compatible con un subconjunto de la API de Ace Stream, que se arranca en local (`127.0.0.1:6878`) al abrir la app.

- Proyecto: https://github.com/outpace-stream/outpace-engine
- Licencia: **GNU AGPL-3.0**. El texto completo está en [composeApp/src/desktopMain/resources/LICENSE-outpace-AGPL-3.0](composeApp/src/desktopMain/resources/LICENSE-outpace-AGPL-3.0).
- Los binarios se distribuyen sin modificar, como un programa independiente que la app ejecuta como proceso aparte:
  - macOS (`macos-x64`, `macos-arm64`) y Windows (`windows-x64`): carpeta `composeApp/src/desktopMain/resources/`.
  - Android (`arm64-v8a`, `armeabi-v7a`, `x86_64`): `composeApp/src/androidMain/jniLibs/*/liboutpace.so`.
- Para obtener el código fuente del motor, visita el repositorio del proyecto indicado arriba y descarga la versión v1.5.1.

Este proyecto **no está afiliado ni respaldado** por Outpace ni por Ace Stream. Los nombres pertenecen a sus respectivos propietarios.

## Otras librerías

| Componente | Uso | Licencia |
|---|---|---|
| [VLC / libVLC](https://www.videolan.org/) | Reproducción de vídeo en escritorio (hay que tener VLC instalado) | LGPL-2.1+ / GPL-2.0+ |
| [vlcj](https://github.com/caprica/vlcj) 4.8.2 | Enlace Java con libVLC | GPL-3.0 |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) | Interfaz | Apache-2.0 |

Si vas a redistribuir la app, revisa las condiciones de estas licencias, en especial la de vlcj y las de AGPL-3.0 para Outpace.

## Aviso de uso

La app es solo un reproductor: no incluye ni aloja canales ni contenido. Cada usuario es responsable de los enlaces que reproduce y de que tiene derecho a verlos.

## Compilar

Necesitas **JDK 21** (con JDK 26 Gradle falla). Cada sistema tiene su script:

| Sistema | Comando | Resultado |
|---|---|---|
| macOS | `./scripts/build-mac.sh` (añade `run` para abrirla) | `dist/main/app/KMP Acestream.app` |
| Windows | `scripts\build-windows.bat` (añade `run` para abrirla) | `dist\main\app\KMP Acestream\KMP Acestream.exe` |
| Android | `./gradlew :composeApp:assembleDebug` | `composeApp/build/outputs/apk/debug/` |

En macOS y Windows también hace falta tener **VLC de 64 bits** instalado.

### Releases automáticas

El workflow [.github/workflows/build.yml](.github/workflows/build.yml) compila las tres versiones en GitHub Actions. Al subir un tag que empiece por `v` (por ejemplo `v0.1.0`), o al lanzarlo a mano desde la pestaña Actions indicando una versión, publica en Releases:

- `KMP-Acestream-windows.zip`
- `KMP-Acestream-macos.zip`
- `KMP-Acestream-android.apk`

Las apps no están firmadas. En macOS puede hacer falta `xattr -cr "KMP Acestream.app"`; en Windows, SmartScreen pedirá confirmación.

## Estructura

- `composeApp/`: interfaz y código de cada plataforma (`commonMain`, `androidMain`, `desktopMain`).
- `shared/`: cliente de la API del motor y repositorio.
- `scripts/`: scripts de compilación para macOS y Windows.
