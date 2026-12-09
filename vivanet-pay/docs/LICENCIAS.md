# Licencias de Vivanet Pay (guía del proveedor)

## Cómo funciona

1. El cliente instala Vivanet Pay y tiene **1 mes de prueba gratis**.
2. Cuando paga, te envía su **código de equipo** (pantalla **Licencia**, botón «Copiar código de equipo»). Ejemplo: `YHENQ-TKJ8Q`.
3. Generas un **código de activación** con el generador y se lo envías por WhatsApp o correo.
4. El cliente lo pega en **Licencia → Activar**. No necesita Internet.

Para renovar se repite el paso 3 con una fecha nueva. El cliente tiene 3 días de gracia después del vencimiento; luego se detiene la captura de pagos (no pierde el historial).

## Generar un código

1. Abre `tools/licencias/generador-licencias.html` con Chrome o Edge (doble clic; funciona sin Internet).
2. Carga el archivo `vivanet-licencias-CLAVE-PRIVADA.txt`.
3. Escribe el nombre del negocio y el código de equipo, elige el plan y la fecha de inicio.
4. «Generar código» → «Copiar mensaje» y pégalo en WhatsApp.

El generador guarda en ese navegador una lista de los códigos emitidos; descárgala en CSV como respaldo.

Planes: Mensual (1 mes), Anual (12 meses), Básico (1 mes) y Prueba extendida (1 mes, útil para dar más días de prueba). La fecha «vigente desde» se puede poner en el futuro para renovar antes de que venza (por ejemplo, desde el día siguiente al vencimiento actual).

## La clave privada

- El archivo `vivanet-licencias-CLAVE-PRIVADA.txt` permite crear licencias. **Quien lo tenga puede activar Vivanet Pay gratis.**
- Guárdalo en tu computador y en una copia de respaldo (USB o gestor de contraseñas). No lo subas al repositorio, no lo envíes por chat ni lo compartas.
- Si lo pierdes, no podrás emitir códigos para las versiones instaladas: habría que generar un par de claves nuevo, cambiar `OFFICIAL_PUBLIC_KEY` en `licensing/LicenseCode.java` y que todos los clientes instalen la versión nueva.
- Si sospechas que alguien lo copió, haz lo mismo (rotar la clave) y reemite los códigos a tus clientes.

## Casos frecuentes

| Situación | Qué hacer |
|---|---|
| El cliente cambió de computador | Pide el código de equipo nuevo y emite un código nuevo. |
| Reinstaló Windows o borró los datos | Cambia el código de equipo: emite uno nuevo. |
| «Este código es para otro equipo» | Revisa que copiaste bien su código de equipo. |
| «Fecha del equipo inconsistente» | El cliente corrige la fecha de Windows y vuelve a pegar su código. |
| Quieres darle más días de prueba | Emite un código con el plan «Prueba extendida». |
