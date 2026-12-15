# Voces de Internet (Azure) para Vivanet Pay

Las voces de Azure (Salomé y Gonzalo de Colombia, Dalia y Jorge de México) suenan mucho más naturales que las de
Windows. Necesitan Internet y una **clave** de un recurso de Voz de Azure.

**Costo:** el plan gratuito (F0) trae 500.000 letras al mes de voces neuronales. Un anuncio tiene unas 60 letras, así
que alcanza para unos 8.000 anuncios al mes (más de 250 al día). Si se acaba el cupo del mes, Azure responde 429 y
Vivanet Pay usa la voz de Windows hasta el mes siguiente; no se cobra nada.

Una sola clave sirve para varios negocios, pero el cupo gratuito se comparte. Con muchos clientes, mejor un recurso
gratuito por cliente.

## 1. Crear el recurso de Voz (una sola vez)

1. Entre a <https://portal.azure.com> con una cuenta de Microsoft. Si es la primera vez, Azure pide crear una cuenta
   gratuita (pide una tarjeta solo para verificar identidad; el plan F0 no cobra).
2. Arriba, en la búsqueda, escriba **Voz** (o *Speech services*) y elija **Servicios de Voz**. Pulse **+ Crear**.
3. Llene:
   - **Grupo de recursos:** *Crear nuevo* → `vivanet`.
   - **Región:** *East US* (o *Brazil South*, más cerca de Colombia).
   - **Nombre:** por ejemplo `vivanet-voz`.
   - **Plan de tarifa:** **Free F0**.
4. Pulse **Revisar y crear** → **Crear** y espere a que diga *La implementación se completó*. Pulse **Ir al recurso**.

## 2. Copiar la clave y la región

En el recurso, menú izquierdo → **Claves y punto de conexión**:

- **Clave 1**: botón de copiar.
- **Ubicación/Región**: por ejemplo `eastus` o `brazilsouth`.

No envíe la clave por WhatsApp ni la pegue en chats: es como una contraseña.

## 3. Ponerla en Vivanet Pay

1. Vivanet Pay → **Voz** → sección **Voces de Internet**.
2. Escriba la **región** (`eastus`), pegue la **clave** y pulse **Guardar clave**. La clave se guarda en el almacén
   seguro de Windows y no se vuelve a mostrar.
3. En **Voz de Internet** elija **Salomé** o **Gonzalo** y pulse **Probar voz**.
4. Debe decir *✔ Voz de Internet lista*. Si dice *Azure rechazó la clave o la región (401)*, revise que la región sea
   exactamente la del recurso.

Para dejar de usarla: elija *Ninguna* en **Voz de Internet**. Para borrar la clave: deje el campo vacío y pulse
**Guardar clave**.
