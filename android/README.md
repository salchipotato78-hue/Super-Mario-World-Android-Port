# Super Mario World para Android

La app se compila sola con GitHub Actions (workflow `android-apk`) y genera `app-debug.apk`.
El APK no lleva ROM ni assets: necesitas generar `smw_assets.dat` con tu propia ROM.

## 1. Generar smw_assets.dat (en tu PC)

1. Pon tu ROM sin cabecera (512 KB, `smw.sfc`) en la raíz del repo.
2. Ejecuta:
   ```sh
   python3 assets/restool.py --rom smw.sfc --no-include-rom
   ```
3. Se crea `smw_assets.dat`. Ese archivo no se sube al repo.

## 2. Pasarlo al teléfono

Al abrir la app, si no hay `smw_assets.dat`, se abre el selector de archivos del teléfono.
Elige el archivo (puedes tenerlo en Descargas, en el almacenamiento interno o en una USB OTG).
La app lo valida y lo guarda en su carpeta privada. No necesitas acceder a `Android/data`.

Si prefieres copiarlo por adb:
```sh
adb push smw_assets.dat /sdcard/Android/data/com.smwport.mario/files/
```

Las partidas se guardan en `saves/` dentro de la carpeta de la app.
`smw.ini` se copia la primera vez y puedes editarlo.

## 3. Controles

Cruceta a la izquierda; A, B, X, Y a la derecha; L y R arriba; SEL, START y RUN abajo.
RUN mantiene Y pulsada hasta que lo vuelves a tocar.
Toca MENÚ (abajo al centro) para mover, cambiar el tamaño o restablecer los botones.
