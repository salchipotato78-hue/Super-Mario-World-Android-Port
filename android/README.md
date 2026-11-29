# Super Mario World para Android

La app se compila sola con GitHub Actions (workflow `android-apk`) y genera `app-debug.apk`.
El APK no lleva ROM ni assets: tú generas `smw_assets.dat` con tu propia ROM.

## 1. Generar smw_assets.dat (en tu PC)

1. Pon tu ROM sin cabecera (512 KB, `smw.sfc`) en la raíz del repo.
2. Ejecuta:
   ```sh
   python3 assets/restool.py --rom smw.sfc --no-include-rom
   ```
3. Se crea `smw_assets.dat`. Ese archivo no se sube al repo.

## 2. Copiarlo al teléfono

La app lee desde su carpeta privada:

```
Android/data/com.smwport.mario/files/smw_assets.dat
```

Con adb:
```sh
adb push smw_assets.dat /sdcard/Android/data/com.smwport.mario/files/
```

La primera vez que abras la app se copia `smw.ini` ahí. Puedes editarlo.
Las partidas se guardan en `saves/` dentro de esa misma carpeta.

## 3. Controles

Cruceta a la izquierda; A, B, X, Y a la derecha; L y R arriba; SEL, START y RUN abajo.
RUN mantiene Y pulsada hasta que lo vuelves a tocar.
