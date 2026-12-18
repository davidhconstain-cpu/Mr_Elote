# Manual de usuario de Vivanet Pay

Este manual es para el dueño o la persona encargada de caja. Explica qué hace Vivanet Pay, cómo se usa cada pantalla y cómo revisar los pagos que la aplicación no puede confirmar por sí sola.

---

## 1. Qué hace Vivanet Pay

Vivanet Pay corre en su computador con Windows. Busca avisos de transferencias entrantes y los organiza:

- **Correos de Nequi Negocios** (pagos por la llave Bre-B) que llegan a una cuenta de Gmail autorizada. Vivanet Pay revisa el correo cada 20 segundos.

> Por ahora solo se leen los correos de **Nequi**. El canal del celular Android (MacroDroid) y los correos de Bancolombia están **desactivados**; el proveedor puede volver a activarlos si el negocio los necesita (`connectors.enabled=gmail,android` y la lista de remitentes de Gmail en la configuración).

Por cada aviso, Vivanet Pay guarda el monto, la entidad, el remitente y la referencia cuando el aviso los trae. Después lo muestra en el **Tablero** y en el **Historial**, y puede anunciarlo por voz.

### Lo que Vivanet Pay NO hace

- **No confirma por sí sola que el dinero llegó.** Una notificación o un correo no es un comprobante bancario.
- **No mueve dinero** ni hace transferencias.
- **No reemplaza el extracto** ni la conciliación bancaria.
- **No pide** su clave de Nequi, su PIN, ni su contraseña de Gmail o de su banco.

Por eso, antes de entregar un producto por un pago, confirme siempre el dinero en la app de Nequi o en su banco.

---

## 2. Instalación

1. Ejecute el instalador de Vivanet Pay que le entregó el proveedor (`VivanetPay.exe` o `.msi`).
2. El instalador se instala solo para su usuario de Windows; no pide permisos de administrador.
3. Si Windows muestra un aviso de **SmartScreen** ("Windows protegió su PC"), confirme que el instalador viene del proveedor antes de continuar.
4. Abra Vivanet Pay desde el menú Inicio o el acceso directo.

La primera vez que abre la aplicación, comienza una **prueba gratuita de 30 días**, sin tarjeta ni medio de pago. En **Licencia** aparece cuántos días faltan y hasta qué fecha dura. Para activar la licencia, vea la sección 4.8.

Sus datos (la base de datos, los registros y los respaldos) se guardan en `%APPDATA%\VivanetPay`, fuera de la carpeta del programa. Actualizar o desinstalar Vivanet Pay **no borra** esos datos.

---

## 3. Primer uso

1. **Abra Vivanet Pay.** Se abre en el **Tablero**.
2. **Inicio automático** (opcional): vaya a **Configuración** y marque *"Iniciar Vivanet Pay al iniciar sesión en Windows"*. Así la aplicación arranca sola cada vez que enciende el computador, en segundo plano.
3. **Conectores**: el proveedor debe dejar listo el conector de Gmail, que arranca por defecto (queda en *Requiere autorización* hasta que lo autorice). Si la pantalla dice *"No hay conectores activos"*, alguien los desactivó en la configuración; comuníquese con el proveedor.
4. **Voz**: vaya a **Voz** y pulse **Probar voz**. Debe escuchar una frase de prueba. Si no suena, revise el volumen de Windows y la sección 9.

---

## 4. Las pantallas

La columna izquierda tiene el menú con las pantallas. Están en este orden: **Tablero, Historial, Pendientes, Conectores, Voz, Configuración y Diagnóstico**.

### 4.1 Tablero

Es la pantalla de inicio. Muestra el día de hoy según la hora de Colombia. Arriba aparece la fila **Nequi Negocios** con el estado de la conexión y la última revisión del correo:

- **Confirmado hoy**: total y cantidad de pagos confirmados automáticamente por una fuente verificada o revisados por usted.
- **Por verificar hoy**: total y cantidad de posibles pagos que aún no están confirmados.
- **Pendientes**: cuántos avisos esperan su revisión. Con el botón **Ir a Pendientes** pasa directamente a esa pantalla.
- **Último movimiento recibido**: tarjeta grande con el monto, quién pagó, la entidad, la hora y el estado del pago más reciente. Si aún no está confirmado, la tarjeta se ve en ámbar.
- **Pagos confirmados de hoy**: lista de los últimos 30 pagos confirmados del día (hora, monto, quién pagó y entidad), del más reciente al más antiguo.
- **Desglose por entidad**: una tabla con cada banco o entidad y sus dos columnas, *Confirmado* y *Por verificar*.
- **Conectores**: el estado de cada fuente (Gmail).
- **Última sincronización**: cuándo se revisó por última vez el correo.
- **Ventana pequeña** (botón arriba a la derecha): abre una ventanita **siempre visible en la esquina inferior derecha** con el total confirmado del día, el último pago (monto, nombre y hora) y, si hay, los pagos por verificar. Se puede arrastrar a otra esquina; con doble clic o **Abrir** vuelve a la ventana completa; se cierra con su X o pulsando otra vez el botón. Si queda abierta, Vivanet Pay la vuelve a mostrar al iniciar. Es opcional.

> Los totales "Por verificar" no son dinero recibido. Son avisos pendientes de comprobar.

### 4.2 Historial

Es la lista completa de movimientos. Puede filtrar por:

- **Fecha** (desde y hasta).
- **Fuente**: Gmail, Android (Nequi), Android (otra app), Manual, o todas.
- **Estado**: *Solo confirmados*, *Solo por verificar*, o un estado específico.
- **Monto mínimo y máximo**. Puede escribirlos como `125000` o `$125.000`.
- **Remitente o referencia**.

Pulse **Buscar** para aplicar los filtros y **Limpiar filtros** para quitarlos. Al seleccionar una fila, el panel de detalle muestra el estado, el motivo, el monto, la entidad, el remitente, la referencia, la fuente y las fechas del pago y de recepción.

Para llevarse la lista a una hoja de cálculo, pulse **Exportar a Excel…** y elija el formato en la ventana de guardado: **Excel (.xlsx)** (encabezado en negrita, montos como número con formato `#,##0`) o **CSV separado por punto y coma**. Ambos conservan las tildes y los montos son números enteros que Excel puede sumar. Los textos que empiezan por `=`, `+`, `-` o `@` se guardan como texto, nunca como fórmula.

### 4.3 Pendientes

Aquí aparecen los avisos que la aplicación no pudo confirmar, o que no pudo leer del todo. Cada uno muestra:

- **Por qué está pendiente** (el motivo).
- **Datos extraídos**: monto, entidad, remitente, referencia, fuente y fecha.
- **Texto original** del aviso o del correo.
- **Validaciones**: las reglas que se revisaron.

Los botones se explican en la sección 6.

### 4.4 Conectores

Muestra una tarjeta por cada fuente activa, con su estado y lo que debe hacer usted:

- **Gmail**: botones **Autorizar Gmail** (o **Volver a autorizar**), **Pausar** o **Reanudar**, **Revocar acceso** y **Cargar archivo de credenciales…** (**Reemplazar credenciales…** si ya hay uno). Si su instalador ya trae las credenciales de Google, solo pulse **Autorizar Gmail** e inicie sesión en el navegador. Si la aplicación dice que falta el archivo de credenciales, pulse **Cargar archivo de credenciales…**, elija el archivo `client_secret….json` que le entregó el proveedor (o que descargó de Google Cloud) y luego pulse **Autorizar Gmail**. Pasos completos en [`GMAIL_OAUTH.md`](GMAIL_OAUTH.md).
- **Android (Nequi)**: botones **Probar recepción**, **Mostrar secreto**, **Rotar secreto**, **Revocar secreto**, **Pausar** o **Reanudar**. Para configurar el celular, vea [`MACRODROID.md`](MACRODROID.md).

Los posibles estados de un conector son:

| Estado | Qué significa | Qué hacer |
|---|---|---|
| Conectado | Recibe avisos con normalidad. | Nada. |
| Desconectado | Sin conexión a Internet o el celular no alcanza el computador. | Revise Internet o el celular. Vivanet Pay vuelve a intentarlo solo. |
| Requiere autorización | La cuenta de Gmail dejó de autorizarse. | Pulse **Autorizar** y siga los pasos en el navegador. |
| Error | Falló algo técnico. | Revise **Diagnóstico**. Si sigue, envíe el paquete de diagnóstico al proveedor. |
| Pausado | La captura está en pausa. | Pulse **Reanudar**. |

### 4.5 Voz

- **Anunciar pagos por voz**: encendido o apagado. Si lo apaga, Vivanet Pay sigue registrando los pagos, pero no habla.
- **Silenciar ahora**: silencia la voz de inmediato, sin cambiar la configuración. Vuelva a pulsarlo para activarla.
- **Probar voz**: reproduce una frase de prueba.
- **Volumen**: de 0 a 100 %.
- **Velocidad**: de -10 a 10. El 0 es la velocidad normal.

La pantalla también indica el motor de voz que usa el equipo.

**Personalidad**

- **Estilo**: *Formal* («Pago recibido por cuarenta mil pesos desde Nequi»), *Alegre* («¡Llegó plata! Cuarenta mil pesos de Juan por Nequi»), *Paisa* («¡Eso, pues! Juan te mandó…») o *Costeño* («¡Ajá, llegó la plata!…»). Las frases se van turnando para que no suene repetitivo, y desde $500.000 los estilos con personalidad celebran la venta grande.
- **Sonido de caja registradora**: un «ding-ding» antes de cada pago confirmado.
- Los posibles pagos (*Por verificar*) siempre se anuncian en tono neutro, sin sonido y con «Verifica el pago», en cualquier estilo.

**Voces de Internet (Azure)**

Voces de Microsoft que suenan como una persona: Salomé y Gonzalo (Colombia), Dalia y Jorge (México). Necesitan Internet y una clave de Azure; el plan gratuito trae 500.000 letras al mes, de sobra para un negocio. Si no hay Internet o Azure falla, el anuncio se dice con la voz de Windows. Cómo sacar la clave: [`VOZ_AZURE.md`](VOZ_AZURE.md).

### 4.6 Configuración

- **Iniciar Vivanet Pay al iniciar sesión en Windows**: arranca la aplicación con Windows, minimizada en la bandeja.
- **Al cerrar la ventana, seguir funcionando en la bandeja del sistema**: si está marcada, la X de la ventana solo oculta la aplicación y sigue detectando pagos (ver sección 7).
- **Zona horaria** (America/Bogota) y **Moneda** (COP): solo lectura. Vivanet Pay siempre trabaja en pesos colombianos y hora de Colombia.

### 4.7 Caja

**Cierre de caja por turnos**

1. Al empezar a atender, escriba el nombre del cajero y pulse **Abrir turno**. Solo puede haber un turno abierto.
2. Durante el turno la tarjeta muestra en vivo cuántas transferencias confirmadas llegaron y por cuánto, por banco. Los pagos «por verificar» se muestran aparte y no se suman.
3. Al terminar, escriba (opcional) cuánto vendió el cajero por transferencia según su registro (caja, cuaderno o sistema) y pulse **Cerrar turno**.
4. Vivanet Pay compara: **✔ Cuadra**, **⚠ Faltan $X** (el cajero registró más de lo que llegó: revise antes de pagarle o despedir al cliente) o **Sobran $X** (llegaron transferencias que el cajero no registró).
5. **Copiar para WhatsApp** copia el cierre listo para enviarlo al dueño.

Los totales del cierre quedan fijos; en **Últimos cierres** puede volver a ver y copiar cualquiera.

**Cierre automático:** viene activado a las **03:00**. Si a esa hora sigue abierto un turno, Vivanet Pay lo cierra solo, con hora de cierre 03:00 y sin el valor del cajero (no hay cuadre); queda en **Últimos cierres** con la observación «Cierre automático a las 03:00». Si el computador estaba apagado, el turno se cierra al volver a abrir Vivanet Pay, igual con hora 03:00. Puede cambiar la hora o desactivarlo en **Caja**, debajo del turno actual.

**Resumen diario al dueño**

Cada día, a la hora elegida, Vivanet Pay envía un correo con: total confirmado por banco, comparación con el día anterior, pago más grande, cierres de caja con sus diferencias y lo que falta revisar.

1. Escriba el nombre del negocio y el correo del dueño (hasta 3, separados por coma), elija la hora, marque **Enviar el resumen todos los días** y pulse **Guardar**.
2. Pulse **Autorizar envío con Gmail**, entre con el Gmail del negocio y acepte «Enviar correo electrónico en tu nombre». Es un permiso aparte: la lectura de pagos sigue siendo de solo lectura y Vivanet Pay nunca borra ni modifica correos.
3. Pulse **Enviar ahora** para probar. El primer correo puede llegar a Spam: márquelo como «No es spam».

Si el computador está apagado a la hora del envío, el resumen pendiente se envía al volver a abrir Vivanet Pay. Si el envío falla, se reintenta cada 15 minutos y aparece un aviso. **Ver resumen de hoy** y **Copiar para WhatsApp** sirven aunque no use el correo.

### 4.8 Licencia

Vivanet Pay trae **un mes de prueba gratuita** que empieza la primera vez que se abre. Después necesita una licencia (mensual o anual).

- **Estado**: prueba gratuita, licencia activa (con plan, negocio y fecha de vencimiento), prueba vencida o licencia vencida.
- **Código de este equipo** (por ejemplo `YHENQ-TKJ8Q`) y el botón **Copiar código de equipo**: envíeselo al proveedor al pagar.
- **Activar o renovar**: pegue el código que le envía el proveedor (empieza por `VP1.`) y pulse **Activar**. Si lo copia de WhatsApp con saltos de línea no importa. Para renovar se hace lo mismo con el código nuevo; no se pierde nada.

Avisos:

- Los últimos 5 días de la prueba o de la licencia aparece un aviso amarillo y un recordatorio diario en la bandeja.
- Cuando vence la licencia pagada quedan **3 días de gracia** para renovar.
- Sin licencia vigente **se detiene la captura de pagos nuevos** (Gmail y celular). El historial, los pendientes, los reportes y las exportaciones siguen disponibles. Al activar el código la captura arranca sola, sin reiniciar.
- Si la fecha de Windows se atrasa a propósito o por error, el estado pasa a «Fecha del equipo inconsistente». Corrija la fecha y hora de Windows y vuelva a pegar su código de activación.
- Cada código sirve solo para el equipo cuyo código se envió. Si cambia de computador, pida un código nuevo con el código del equipo nuevo.

### 4.9 Diagnóstico

Pantalla para revisar el estado técnico y para copias de seguridad:

- Versión de la aplicación, licencia y prueba.
- Estado de la base de datos y **Verificar integridad**.
- **Último error registrado** (ya sin datos sensibles).
- **Abrir carpeta de logs**.
- **Hacer respaldo ahora** y **Restaurar respaldo…** (sección 8).
- **Exportar paquete de diagnóstico…**: crea un archivo ZIP con la versión, el estado de los conectores y los registros, con tokens, claves y correos enmascarados. No incluye la base de datos. Envíelo solo al soporte del proveedor.

---

## 5. Pago confirmado y posible pago: ¿cuál es la diferencia?

Vivanet Pay separa dos cosas que pueden parecerse:

| Lo que ve en pantalla | Qué significa | Cómo se ve |
|---|---|---|
| **Confirmado** | Un pago que **Vivanet Pay confirmó automáticamente** porque viene de una fuente verificada (aviso de Nequi por el canal autenticado del celular, o un correo de Nequi/Bancolombia con DKIM y SPF/DMARC válidos), o que usted revisó y validó en Pendientes. | Aparece en el Tablero como *Confirmado hoy*. La voz dice *"Pago recibido por … pesos desde …"*. |
| **Por verificar** | Un posible pago. Vivanet Pay recibió el aviso, pero no tiene evidencia suficiente para afirmar que el dinero llegó. | Aparece en el Tablero como *Por verificar hoy*, con el estado *Por verificar* o *Pendiente de revisión*. |

Otros estados que puede ver en el Historial:

- **Duplicado**: el mismo aviso llegó dos veces (por ejemplo, un reenvío de MacroDroid). No se cuenta ni se anuncia.
- **Rechazado**: el aviso no cumple las reglas, por ejemplo, un monto de cero o en otra moneda. O usted lo descartó en Pendientes.
- **Error**: falló algo técnico. Revise **Diagnóstico**.

### ¿Por qué una notificación no basta?

- Las transferencias entre cuentas Nequi **no siempre generan un correo**. Por eso el aviso llega del celular, y un celular puede mostrar una notificación que no corresponde a un abono real.
- Una notificación puede ser una prueba, un reenvío, una notificación de otra cuenta o una transacción que después se revierte.
- El dinero se da por recibido cuando lo confirma su banco o Nequi, no cuando llega el aviso.

Por eso, cuando el aviso **no** cumple las reglas de una fuente verificada (formato dudoso, confianza baja, posible duplicado, correo sin autenticación válida), la voz dice *"Nueva notificación de [entidad] por [monto] pesos. Verifica el pago."* y **no** dice *"Pago recibido"*. La frase *"Pago recibido"* solo se usa para pagos confirmados.

**Riesgo que usted aceptó:** la confirmación automática se basa en una notificación o un correo, que **no es un comprobante bancario**; revise su app de Nequi o banco ante cualquier duda. Si prefiere confirmar cada pago a mano, desactive *Configuración → Confirmar automáticamente pagos de fuentes verificadas*. Los avisos históricos (sincronización inicial de Gmail) pueden quedar confirmados pero nunca se anuncian por voz.

---

## 6. Cómo revisar los pendientes

Revise la pantalla **Pendientes** al menos una vez al día, o cuando el Tablero indique pendientes.

1. Seleccione el aviso en la lista.
2. Lea el **motivo** y los **datos extraídos**.
3. **Revise el dinero en su banco o en Nequi** (en el historial de la app, no en la notificación).
4. Elija una acción:

| Botón | Cuándo usarlo | Qué pasa |
|---|---|---|
| **Validar (ya lo vi en mi banco)** | Confirmó el abono en su banco o en Nequi. | El pago pasa a **Confirmado**. Queda registrado quién lo validó. |
| **Descartar…** | El aviso no corresponde a un pago real, o es un duplicado. | Le pedirá un **motivo** obligatorio. El aviso queda como **Rechazado** y no se borra. |
| **Mantener pendiente** | Aún no puede comprobarlo. | El aviso sigue en Pendientes. Queda constancia de la revisión. |

Notas importantes:

- Un aviso **sin monto** no se puede validar. Si el texto no trae el monto, use **Descartar** o **Mantener pendiente**.
- Validar y descartar **no se pueden deshacer desde la aplicación**. Quedan registrados en la auditoría.
- Si detecta un error en el monto, no hay forma de corregirlo en la aplicación. Descarte el aviso con el motivo *"monto incorrecto"* y anote el pago correcto en su registro habitual.

---

## 7. Silenciar la voz y usar la bandeja

### Silenciar la voz

- Desde **Voz**: pulse **Silenciar ahora**.
- Desde la bandeja del sistema: clic derecho sobre el icono de Vivanet Pay → **Silenciar voz**. Para volver a activarla, **Activar voz**.
- Para apagarla de forma permanente: en **Voz**, desmarque **Anunciar pagos por voz**.

Mientras la voz está silenciada, Vivanet Pay sigue registrando los pagos y muestra un aviso visual.

### La bandeja del sistema

El icono de Vivanet Pay está junto al reloj de Windows. Desde su menú puede:

- **Abrir Vivanet Pay**: muestra la ventana.
- **Ventana pequeña**: muestra u oculta la ventanita de la esquina (vea 4.1).
- **Pausar captura** / **Reanudar captura**: detiene o reanuda la detección de pagos en todos los conectores.
- **Silenciar voz** / **Activar voz**.
- **Estado de conectores**: el estado de cada fuente.
- **Salir**: cierra la aplicación por completo. Le pedirá confirmación, porque mientras esté cerrada **no se detectarán pagos**.

Si en **Configuración** dejó marcado *"seguir funcionando en la bandeja"*, al pulsar la X de la ventana la aplicación se oculta, pero **sigue funcionando**. Esto es lo normal.

---

## 8. Respaldo y restauración

### Respaldos automáticos

Cada vez que abre Vivanet Pay, la aplicación guarda una copia de la base de datos en la carpeta `backups` dentro de `%APPDATA%\VivanetPay`. Estas copias **no se borran solas**: revise el espacio en disco de vez en cuando.

### Respaldo manual

1. Vaya a **Diagnóstico**.
2. Pulse **Hacer respaldo ahora**. Le indicará dónde quedó el archivo.

### Copiar los respaldos fuera del computador

Los respaldos están en el **mismo disco** que la aplicación. Si el disco falla, se pierden. Recomendamos copiar la carpeta `backups` a una memoria USB o a un disco externo cada semana.

### Restaurar un respaldo

1. Vaya a **Diagnóstico** → **Restaurar respaldo…** y elija el archivo `.db`.
2. Lea la advertencia: los datos actuales se **reemplazan** por los del respaldo. Los movimientos posteriores a esa copia **se pierden**.
3. Confirme. Vivanet Pay se detiene y se cierra.
4. Vuelva a abrir la aplicación.

Antes de restaurar, haga un respaldo de la situación actual para no perder nada.

---

## 9. Problemas frecuentes

**No suena la voz.**
Revise que *Anunciar pagos por voz* esté marcado y que la voz no esté silenciada (en **Voz** y en la bandeja). Revise el volumen de Windows y pulse **Probar voz**. Si la prueba falla, abra **Diagnóstico** y revise el último error.

**Un pago que sí llegó aparece como "Por verificar".**
Es lo esperado. Vivanet Pay no confirma pagos por sí sola. Revise el dinero en su banco o en Nequi y pulse **Validar** en **Pendientes**.

**Un mismo pago aparece dos veces.**
Vivanet Pay lo detecta como **Duplicado** cuando llega con el mismo identificador. Si el mismo pago llega por el celular y por Gmail, el segundo aviso queda como **Duplicado (corroboración)** enlazado al primero y **no** se cuenta dos veces ni pasa por Pendientes. Solo queda en **Pendientes** como posible duplicado cuando no se puede emparejar con seguridad (por ejemplo, un correo sin firma válida, o la misma notificación repetida en pocos minutos). En ese caso, descarte el que sobra con el motivo *"duplicado"*.

**El celular no envía avisos.**
Revise que el celular y el computador estén en la **misma red Wi-Fi**, que el computador esté encendido y que MacroDroid no esté cerrado por el ahorro de batería. El proveedor puede ayudarle con la configuración. Detalles en [`MACRODROID.md`](MACRODROID.md).

**Gmail dice "Requiere autorización".**
Pulse **Autorizar Gmail** en **Conectores** y vuelva a iniciar sesión en Google. Si primero pide el archivo de credenciales, use **Cargar archivo de credenciales…**. Si la app de Google está en modo *Prueba*, la autorización caduca cada 7 días. Vea [`GMAIL_OAUTH.md`](GMAIL_OAUTH.md).

**Gmail o Android aparece como "Desconectado".**
Es temporal. Revise Internet o el celular; la aplicación reintenta sola. Si lleva mucho tiempo desconectado, use **Probar recepción** (Android) o revise **Diagnóstico**.

**Un aviso aparece en Pendientes y no trae monto o entidad.**
El banco cambió el formato del aviso, o no es uno de los que Vivanet Pay reconoce. Lea el motivo en el panel de detalle. Revise el texto original y decida: validar (si confirmó el dinero), descartar o mantener pendiente.

**Aparece la alerta "la conexión de [fuente] está desconectada".**
Vivanet Pay avisa por voz y en pantalla. Siga la tabla de la sección 4.4.

**Pasó la prueba de 30 días.**
Vivanet Pay detiene la captura de pagos nuevos. Copie el código de equipo en **Licencia**, envíeselo al proveedor y pegue el código de activación que le devuelve (sección 4.8).

---

## 10. Privacidad y seguridad

- Vivanet Pay **nunca pide** la clave de Nequi, el PIN, ni la contraseña de Gmail o del banco. Si alguien le pide esos datos en nombre de Vivanet Pay, no los entregue y avise al proveedor.
- Para Gmail, la autorización se hace en la **página de Google**. El permiso para leer pagos es **solo de lectura**. Si activa el resumen diario, se pide aparte un permiso **solo de envío** para mandar ese correo; Vivanet Pay nunca borra ni modifica correos. Además, solo procesa los correos de los remitentes configurados.
- El **secreto del celular** (el que se muestra en **Conectores → Android**) es como una contraseña. No lo envíe por WhatsApp. Si cree que alguien lo vio, pulse **Rotar secreto** (el anterior sigue valiendo unos minutos) o **Revocar secreto** (deja de funcionar al instante).
- Los registros (logs) ocultan tokens, claves y correos. El paquete de diagnóstico no incluye la base de datos.
- Si cambia de equipo o pierde el celular, revise **Conectores** y revoque el acceso correspondiente.

Para revocar el acceso de Gmail también puede entrar a <https://myaccount.google.com/permissions>, buscar Vivanet Pay y pulsar **Quitar acceso**.

---

## 11. Preguntas frecuentes

**¿Puedo exportar los movimientos a Excel?**
Sí. En el Historial, **Exportar a Excel…** guarda un archivo `.xlsx` o un CSV separado por punto y coma. No hay exportación a PDF.

**¿Hasta cuándo se guardan los movimientos?**
Los movimientos no se borran desde la aplicación. Los registros (logs) se conservan 30 días. Los respaldos se conservan hasta que los borre manualmente. La política final de conservación está pendiente de decisión.

**¿La aplicación necesita Internet?**
Sí, para recibir los correos de Nequi en Gmail.

**¿Qué pasa si el computador se apaga?**
Mientras esté apagado, Vivanet Pay no recibe avisos. Los correos de Gmail que llegaron en ese tiempo se leen al volver a iniciar la aplicación. **No anuncia por voz los avisos antiguos** (de más de 15 minutos).

**¿Por qué los importes no tienen decimales?**
Vivanet Pay trabaja en pesos enteros, como `$125.000`. Un aviso con centavos no se redondea: pasa a revisión.

**¿Puedo cambiar la voz o el remitente en el anuncio?**
Sí, en la pantalla **Voz**:
- **Decir el nombre de quien paga**: viene activado ("Pago recibido de Ana Pérez por cincuenta mil pesos desde Nequi."). Desactívelo si no quiere que los clientes escuchen los nombres.
- **Voz**: elija entre las voces instaladas en Windows y pulse **Probar voz**. *Automática* usa una voz en español, de preferencia de Colombia. Para tener más voces: Configuración de Windows → Hora e idioma → Idioma y región → Español → Opciones → Voz.
- **Volumen** y **velocidad**.

---

## 12. Cuándo llamar al proveedor

- Un conector sigue en **Error** después de revisar **Diagnóstico**.
- Hay un problema de integridad de la base de datos.
- Necesita activar la licencia.
- Necesita cambiar un conector, un remitente o la configuración técnica.

Antes de llamar, tenga a la mano la **versión** de Vivanet Pay (en **Diagnóstico**) y, si el proveedor lo pide, el **paquete de diagnóstico**. El soporte nunca le pedirá contraseñas, PIN ni acceso remoto a su equipo sin su autorización.
