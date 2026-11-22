# Cartera

Lector de pases `.pkpass` (Apple Wallet) para Android / GrapheneOS. Local, sin Google, sin permiso de red.

- Abre `.pkpass` desde el navegador, el correo, el gestor de archivos o con *Compartir → Cartera*; también con el botón **Añadir**.
- Muestra el pase con sus colores, logo, strip, campos (traducidos con `pass.strings`) y el código (QR, PDF417, Aztec, Code128) generado en el móvil.
- Al abrir un pase sube el brillo al máximo y mantiene la pantalla encendida.
- Reimportar el mismo pase lo sustituye (misma `passTypeIdentifier` + `serialNumber`).

## Qué no hace
- No verifica la firma del pase (solo lo lee). Importa solo pases de fuentes de confianza.
- No actualiza pases por red (`webServiceURL`) ni avisa por ubicación/hora: no tiene permiso de internet.

## Compilar
Push a `main` → GitHub Actions compila y publica `cartera.apk` en la release `latest`.
Si falla, el error queda en la rama `ci-logs` (`errors.log`).
