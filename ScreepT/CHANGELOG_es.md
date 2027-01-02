## 0.9.137 - 2027-01-02

> No se pierde nada, segunda parte: textos sin guardar, chats, notas y actualizaciones

### Improved
- **Después de un bloqueo o un cierre forzado vuelven las pestañas**, también las de archivos guardados, con la misma delante.
- **Actualización:** si se interrumpe, ScreepT vuelve a la versión anterior o completa la nueva. En el último instante aún puede detenerse con el enlace para descargarlo otra vez: tus datos se conservan.
- Guardar sobre un archivo existente ahora pregunta también para PDF, registros, notas y grabaciones, y ScreepT avisa si otro programa ha cambiado un archivo.
- Abrir, guardar, formatear y reemplazar es más rápido en archivos grandes; las pestañas, los registros y las ventanas cerradas ocupan menos memoria.

### Fixed
- **Los textos nunca guardados** de una pestaña nueva podían borrarse en el siguiente inicio, sin preguntar, si entretanto se abría otra copia de ScreepT, si se usaba otro archivo de ajustes o si los ajustes no se podían escribir.
- **Chat seguro:** los mensajes que llegaban mientras cerrabas el chat podían perderse aunque constaran como entregados; de más de 200 mensajes en espera no se guardaban todos; al volver a abrir podían aparecer desordenados.
- **Chat seguro, privacidad:** la foto de perfil podía contener el lugar donde se tomó. También se limpia la que ya elegiste.
- **Panel de shell:** al pulsar Ejecutar otra vez sin hacer clic en el texto, la orden podía salir sin la última letra. Las respuestas a un programa que pregunta ahora le llegan, una sola vez.
- **Imágenes clave:** generar una de nuevo con «sobrescribir» borraba la anterior antes de tener lista la nueva.
- **Seguridad de las actualizaciones:** un archivo que no se podía leer pasaba el control de su huella, y al iniciar se podían cargar otros archivos de programa de la carpeta. Ahora solo se usan los verificados.
- **Ajustes:** ScreepT no arrancaba si el archivo de ajustes faltaba o estaba dañado, o tras importar los de otra versión. Dos copias abiertas ya no se borran entre sí entradas del vault y notas.
- **Formatear** podía cambiar el texto en algunos lenguajes (cadenas de varias líneas, yml, SQL, JSP...). En caso de duda ahora lo deja como está.
- **Base64** perdía emojis y acentos; cifrar o descodificar un texto quitaba espacios al principio y al final.
- **LogSearch:** `"-Xmx"` entre comillas ocultaba las líneas en vez de encontrarlas; algunas expresiones con corchetes omitían líneas.
- **Árbol de archivos:** Eliminar en el menú contextual podía actuar sobre el archivo seleccionado antes.
- **Notas rápidas, Markdown, macros, calculadora:** varios casos en que se perdía un texto o el resultado era incorrecto.
- **Imágenes:** la conversión por lotes y la limpieza de metadatos podían reemplazar otros originales; TIFF de varias páginas y PSD transparentes.
- «Generar al azar» a partir de una palabra a menudo no hacía nada. Con teclados extranjeros, AltGr y una letra podían abrir una herramienta mientras escribías.
- El final de un archivo escrito en una sola línea larguísima ya no bloquea el editor. Abrir uno de 1 MB sigue siendo lento.

## 0.9.136 - 2027-01-01

> Chat segura: respuestas, reacciones, fotos preparadas, y no hace falta estar en línea a la vez

### New
- **Chat segura: responde a un mensaje y reacciona con un emoji.** Clic derecho en un mensaje. Funcionan también con la app de Android; las versiones antiguas los ven como texto.
- **Chat segura: las fotos y los vídeos se preparan antes de salir**: más pequeños si quieres, y sin el lugar, la fecha ni la cámara.
- **Chat segura: los archivos y las invitaciones esperan a quien no está en línea** y salen solos, también después de cerrar ScreepT. Un archivo o un mensaje en espera se puede detener.
- **Como administrador (Windows) se pueden arrastrar archivos desde el Explorador**, y las búsquedas por nombre y contenido y el filtro del árbol son más rápidos en discos NTFS grandes.
- El título y un escudo arriba a la derecha muestran con qué permisos funciona ScreepT.

### Improved
- Code Comparator funciona con Java 17 y posteriores.
- Chat segura: muchos mensajes juntos ya no bloquean la ventana, y los archivos de un chat guardado se leen solo cuando hacen falta: menos memoria.
- Chat segura: las direcciones antiguas de quien cambia mucho de red ya no se acumulan, así que se conecta antes.

### Fixed
- **Chat segura, privacidad:** las fotos HEIC, WebP, AVIF, TIFF y RAW podían salir con el lugar donde se tomaron. Ahora se limpian, o ScreepT dice que no puede. La limpieza vuelve a estar siempre activa para los siguientes archivos.
- **Chat segura:** un archivo se perdía si cerrabas el chat mientras salía; los archivos llegaban en otro orden; un enlace largo hacía ilegible todo el mensaje; un mensaje en espera salía aunque lo hubieras eliminado.
- **Chat segura:** "Eliminar para todos" podía quitar otro mensaje con las mismas palabras; una reacción podía pasar a otro mensaje; una respuesta perdía la cita al mirar otro chat.
- **Chat segura:** un chat guardado que se ha dañado se repara, sin perder lo que llega después.
- **Reiniciar y luego Cancelar** con archivos sin guardar reiniciaba igualmente. Si respondes No a los permisos de administrador, ScreepT vuelve como estaba.
- **Los textos recuperados tras un bloqueo** ya no tapan un archivo cambiado mientras tanto: se abren en su propia pestaña.
- Image Studio: un JPEG dañado podía darse por limpio aunque aún tuviera metadatos.
- LogSearch: avisa cuando un log UTF-16 se ve solo en parte porque el disco está lleno, y borra las copias temporales que dejó un bloqueo.

## 0.9.135 - 2026-12-31

> Ya no se pierde nada: textos sin guardar, chats, nombres y acentos

### New
- **Editor de archivos: los textos sin guardar vuelven tras un fallo.** Cada 30 segundos se copian aparte, en la carpeta de datos de ScreepT de tu usuario (en claro, nunca las pestañas cifradas); un cierre normal borra las copias. Sigue la opción de guardado automático de los archivos temporales.
- **LogSearch lee los logs UTF-16** (PowerShell, SQL Server...), también mientras crecen. La búsqueda en archivos también encuentra textos en archivos UTF-16.
- Un doble clic en un PDF lo abre en su visor, si el visor de PDF y Tesseract están instalados.
- CreepT: las propiedades principales del formato de archivo tienen ahora una demostración verificada por ordenador en Lean 4 (el diseño, no el código). Véase el paper en la guía.

### Improved
- **Chat seguro: los chats nuevos se guardan en este PC desde el principio**, cifrados, y lo que recibes se escribe al momento. Si un chat no guardado fuera a perder mensajes, ScreepT pregunta antes de cerrar.
- Muchos más textos traducidos en todos los idiomas y errores más claros: cuando falta internet, el chat y los plugins lo dicen.
- Textos difíciles o imposibles de leer con el tema claro, caracteres chinos y japoneses mostrados como cuadrados, nombres cortados con un zoom del 125% o más.
- Las preguntas peligrosas (archivos borrados para siempre, imágenes clave) tienen No como respuesta preparada.

### Fixed
- **Guardar como** cambiaba el nombre escrito (`app.properties` pasaba a ser `app.txt`) y el editor añadía un salto de línea final que no existía.
- **Editor de archivos:** escritura lentísima con el mapa abierto; una ventana que no aparecía si un archivo de la última sesión no se podía leer; nombres con coma perdidos de los archivos recientes; el mismo archivo en dos pestañas.
- **CreepT:** interrumpir no detenía los modos modernos; en Linux y Mac no pasaba nada a partir de la segunda vez; la importación de un workspace cifrado no funcionaba.
- **Con un idioma distinto del inglés, los datos podían aparecer traducidos:** celdas de una hoja, nombres de archivos, resultados de comandos.
- **Calculadora:** resultados erróneos en cadenas como 8-3-2, en las ecuaciones y en la diferencia entre dos fechas.
- **Image Studio:** errores de memoria con las fotos del teléfono, un filtro siempre negro.
- **Cargar configuración** aceptaba cualquier archivo y restablecía todas las opciones.
- **Consola:** acentos rotos en nombres y errores; Detener dejaba vivo el programa.
- LogSearch: al escribir, cada letra saltaba al resultado siguiente.
- Chat seguro: el nombre de la cuenta de Windows se proponía, y se enviaba a los grupos, como tu nombre.
- Markdown Viewer y Code Comparator (actualiza los plugins): guardar un archivo con la antigua codificación de Windows estropeaba sus acentos.

## 0.9.134 - 2026-12-30

> Una casa nueva para el chat, notas en común, Google Drive recuperado

### New
- **Notas rápidas, workspaces dentro de workspaces.** Hasta cuatro niveles, como carpetas, que se eligen en un árbol, con los favoritos y los últimos usados arriba.
- **Notas rápidas, workspaces compartidos.** Varias personas escriben en las mismas notas a través de una carpeta que todas ven (Google Drive, OneDrive, Dropbox, un disco de red), sin dar ninguna cuenta a ScreepT. Funciona también sin conexión y lo une todo después; si dos personas cambian la misma nota quedan los dos textos. En esa carpeta las notas son texto simple: quien la ve puede leerlas.
- Editor de archivos: workspaces favoritos, arriba en el menú de workspaces.
- Chat seguro: copia de seguridad y restauración de claves, contactos, grupos y chats guardados en un solo archivo cifrado, el mismo en PC y Android.
- Chat seguro: confirmaciones de lectura, que se pueden desactivar.
- Chat seguro: cuánto tráfico del día se ha usado en el servidor, en los ajustes y antes de enviar un archivo. Política de privacidad a un clic.

### Improved
- **Chat seguro, servidor nuevo y mucho más rápido:** `https://chat.am-design-development.com/v1`, abierto a todos, con [código abierto](https://github.com/AlessioMoraschini/scpt-link-relay). Quien tenía el servidor de ScreepT pasa solo, cualquier otra dirección se mantiene. **Tú y tus contactos debéis usar el mismo servidor: ellos también tienen que actualizar** (0.6.7 o posterior en Android).
- Chat seguro: eliminar para todos funciona también con archivos y grupos. Una clave nueva pide una contraseña de al menos 16 caracteres y muestra lo robusta que es.
- Los agradecimientos citan a Agostino Buttarelli, amigo y primer probador de verdad de ScreepT.

### Fixed
- **Google Drive y otros discos que llegan tarde.** Si el disco no está listo cuando arranca ScreepT, el workspace, los recientes y los archivos abiertos ya no se pierden: se abren solos cuando llega, aunque haya cambiado la letra o la ruta de una carpeta compartida.
- Chat seguro: un archivo enviado justo cuando el otro lado devolvía la línea podía perderse.
- Editor de archivos: el pegado en bloque vuelve a funcionar con Java 9 y posteriores.

## 0.9.133 - 2026-12-29

> Sitio para mucha más gente en el mismo servidor

### Improved
- **Chat seguro, líneas solo cuando hacen falta.** Un chat que pasa por el servidor ocupa una línea solo mientras escribes, envías un archivo o un grupo tiene novedades, y la devuelve tras unos tres minutos de silencio. Antes cada pareja de contactos con ScreepT abierto mantenía una, aunque no se dijera nada. Sigues viendo quién está, el primer mensaje tras un silencio puede tardar uno o dos segundos más, y un archivo espera la línea por sí solo.
- **Grupos.** Las novedades llegan también a los miembros que en ese momento no tienen línea, incluso a través de un amigo común.
- **Eliminar para todos** funciona también sin línea.
- Funciona con las versiones anteriores: la línea se libera solo entre dos dispositivos que tengan ambos esta (0.6.4 en Android).

## 0.9.132 - 2026-12-28

> Siempre en contacto

### New
- Chat seguro: escribe también a quien no está. Si el chat puede usar el servidor, tus mensajes esperan allí, sellados (no puede leerlos), y tu contacto los encuentra un instante después de abrir ScreepT, aunque tu PC ya esté apagado. Se borran del servidor en cuanto llegan, como máximo a los 30 días. Ambos necesitáis esta versión (0.6.2 en Android), el servidor permitido para ese chat y haber estado en línea a la vez una vez desde la actualización. Los archivos y grupos siguen necesitando a ambos en línea, o el relay del grupo.

### Improved
- Editor de archivos: la fuente predeterminada vuelve a ser Consolas. Quien pasó a la nueva con la 0.9.131 la recupera; cualquier otra fuente se queda.
- Chat seguro: cada mensaje dice dónde está (aún no enviado, en el servidor, entregado), y un chat con mensajes en espera explica por qué y qué hacer, con un botón.
- El relay iniciado desde ScreepT explica en su ventana qué es, cómo se usa y quién puede usarlo, y muestra cuántos chats pasan por él. También tiene límites por dirección: una sola persona no puede llenarlo.
- Chat seguro: ya no hace falta reconectar a mano. Al abrir el chat, elegir un contacto o despertar el PC, las líneas que solo parecen vivas se encuentran y se rehacen en pocos segundos, aunque el otro haya cambiado de red o dirección. Si no tocas nada, se da cuenta solo en medio minuto aproximadamente (ambos necesitan esta versión, y el servidor 0.1.4).
- Chat seguro: si el servidor solo deja entrar a quien tiene el código de acceso (sigue en desarrollo), ScreepT lo dice, con dónde escribir el código y qué hacer sin él. Si el servidor está ocupado, el chat espera en vez de caerse.
- Chat seguro: el relay iniciado en este PC muestra las direcciones para enviar, para la misma red y desde fuera, cada una con su botón Copiar. Con UPnP activo también pide al router que abra el puerto.
- La página de inicio tiene también un botón para el chat seguro.

### Fixed
- Chat seguro: dos contactos cuya línea caía en el peor momento podían buscarse en el servidor sin encontrarse nunca.

## 0.9.131 - 2026-12-28

> Todo de un vistazo

### New
- Chat seguro: los chats e invitaciones nuevos funcionan también fuera de casa, incluso con datos móviles. Primero os conectáis directamente; si no se puede, el chat pasa solo por el SCPT Link Server, que nunca ve lo que escribís. Para no usarlo nunca basta desmarcar una casilla en Ajustes > Servidor. Los chats que ya tenías quedan como los configuraste. Y a quien tiene un nombre de usuario en el mismo servidor se le invita por nombre, sin copiar nada. Los nombres de usuario conservan las mayúsculas.
- Chat seguro, Ajustes > Conexión: un botón inicia un relay en este PC, en su propia ventana. Sigue encendido hasta que la cierres, incluso sin ScreepT, y nunca hay más de uno.
- Chat seguro: cuando una conexión falla dice por qué (chat cerrado, redes distintas, nadie responde, invitación no válida, contacto no reconocido) y qué hacer. También avisa si un dispositivo de tu red sigue llamando sin estar en tus contactos.
- Chat seguro: Ajustes > Conexión muestra si el cortafuegos de este PC deja entrar el chat y lo abre (o quita las reglas) con un botón, en Windows y Linux (ufw, firewalld). Nada cambia si no lo pides.
- Editor de archivos, panel Estructura (Alt+O): clases, funciones y títulos del archivo siempre junto al texto, con un filtro; sigue el cursor. También para JSON, XML y HTML.
- JSON y XML: el primer error se subraya mientras escribes, con línea, columna y motivo. En el menú Texto: comprobar, formatear y compactar en una línea.
- ScreepT te guía desde el primer minuto: una bienvenida con sus mejores funciones y luego una pequeña tarjeta la primera vez que abres cada sección o herramienta. Con las flechas las recorres todas, desde la más útil. Se desactiva desde la tarjeta o en Opciones generales.
- Ayuda, Enséñame algo nuevo sobre ScreepT: todas las funciones que vale la pena conocer por orden de importancia, con anterior y siguiente, listas para probar.
- Nuevo tema ScreepT Neon, ciberpunk pero cómodo para la vista: en las preferencias de la interfaz, con su propio tema para el editor (screept-neon).

### Improved
- Menos memoria mientras trabajas: tras un archivo grande o una búsqueda larga, ScreepT devuelve la memoria al sistema cuando haces una pausa o lo minimizas.
- Menú Ayuda ordenado: guía, licencia y novedades juntas, luego las actualizaciones, y los registros en su propio menú. Página de inicio, reinicio y salida están ahora en Archivo.
- Ir al símbolo: reconoce mejor TypeScript y ya no muestra un "if" como función.
- Abrir un archivo desde el menú contextual de Windows es más rápido, y con el launcher oculto hay una sola ventana de carga en lugar de dos.
- Editor de archivos: nueva fuente predeterminada, algo más llena y suave (Source Code Pro si el PC la tiene), tan grande como el texto del Terminal de Windows. Quien usaba la anterior pasa a esta una sola vez; cualquier otra fuente se queda.
- Editor de archivos: el zoom mantiene quieto el texto bajo el ratón; con el ratón en otro sitio, la línea del cursor.
- Iconos más pequeños a la derecha de la barra de menús.
- Varios archivos abiertos a la vez desde Windows con ScreepT cerrado van a una sola ventana.

### Fixed
- Windows: también los archivos con un % en el nombre se abren desde el menú contextual.
- Ir al símbolo: los nombres del archivo ya no se traducen.
- Editor de archivos: una pestaña cerrada libera su memoria; antes su texto seguía en memoria hasta salir.
- Editor de archivos: los números de línea ya no cambian de tamaño tras un zoom.
- Visor de Word, Excel y OpenDocument: legible también con los temas oscuros, y los colores siguen al tema cuando lo cambias.
- Primer inicio: la bienvenida podía no aparecer.
- ScreepT Light: el botón principal de los diálogos tenía texto blanco sobre blanco.
- Actualizaciones: se eliminan las licencias de las bibliotecas que ya no se usan, así la lista corresponde a la versión instalada.

## 0.9.130 - 2026-12-28

> Marcadores y cambios siempre a mano

### New
- Editor de archivos, marcadores: Ctrl+Mayús+F2 los quita todos, el clic derecho en el margen abre la lista con una vista previa de cada línea, y al dejar el ratón sobre una bandera se ven su posición y las teclas.
- Editor de archivos: F7 y Mayús+F7 van al cambio siguiente y anterior desde el último guardado. Todas estas teclas se pueden cambiar en Texto, Atajos de teclado.
- Mapa del documento: muestra las líneas cambiadas con los mismos colores del editor, actualizadas mientras escribes, y los marcadores. La franja de al lado resume todo el archivo: haz clic para saltar al punto.

### Fixed
- Los marcadores se quedan en sus líneas cuando un archivo se vuelve a leer del disco; antes acababan todos en la primera línea.
- Linux: carpetas, archivos y páginas web se abren también en escritorios sin integración con Java, el panel de red encuentra la puerta de enlace sin netstat, el botón de la carpeta de inicio automático abre la correcta, y el reinicio como administrador, solo para Windows, ya no puede dejar ScreepT a medio cerrar.

## 0.9.129 - 2026-12-28

> Voz y dictado, todo en tu PC, y palabras más claras sobre lo que aún es beta

### New
- Dictado: hablas y ScreepT escribe, con puntuación, en el editor de archivos, en las notas rápidas y en el chat seguro (Ctrl+Alt+Mayús+Espacio).
- Lectura en voz alta con voces naturales en siete idiomas, 17 para elegir: la frase se resalta, con pausa, salto, velocidad y volumen en una barra bajo el texto.
- Las voces y los modelos se descargan solo si lo pides y luego funcionan sin internet: ningún texto ni grabación sale del PC. Hace falta la versión 2 del plugin TextToSpeech.
- Personalizar interfaz y herramientas, Voz y dictado: voz, altavoces, micrófono, volúmenes, pruebas y opciones avanzadas.
- Estudio de voz (Plugins, Speech Plugin): convierte un texto en un archivo de audio, eligiendo voz, velocidad y formato, o grabaciones y vídeos en texto o subtítulos (.srt), también muchos archivos seguidos. Siempre muestra por dónde va y cuánto falta, y lo ya escrito no se pierde.

### Improved
- Menú Preferencias: los ajustes del launcher tienen su propio icono.
- Barra del editor de archivos: el botón Base64 es tan grande como los demás y abre un menú para codificar o decodificar.
- Panel del portapapeles: el texto usa la fuente y el tamaño de la interfaz, en lugar de una propia más grande.
- Menos memoria: unos 80 MB menos en reposo y mucha menos después de abrir y cerrar muchos archivos. Las pestañas cerradas, el mapa del editor y la búsqueda de archivos por nombre devuelven ahora todo lo que usaban.
- Arranque más rápido, sobre todo cuando ScreepT se abre en el editor de archivos.
- Nueva memoria inicial predeterminada, 48 MB en lugar de 128: crece solo cuando hace falta. Un valor elegido por ti no se toca.
- Crypter y el chat seguro dicen con más claridad, antes de usarlos y en la licencia, que están en beta, no verificados por expertos independientes y sin garantía; el código está abierto en GitHub.
- El icono de Creepter en el menú se ve bien también en los temas oscuros.
- Launcher: los botones están ahora en filas iguales y simétricas, y los ajustes de red y proxy tienen un botón con su nombre.
- Launcher: los botones del icono del escritorio y del menú Inicio dicen lo que hacen. Crean o quitan el acceso directo y, si es de otra copia de ScreepT, lo pasan a esta, así nunca hay más de uno (Windows).
- Opciones genéricas y Personalizar interfaz y herramientas tienen a la izquierda el árbol de las secciones; la búsqueda filtra el árbol y la página mientras escribes.
- "Personalizar gráficos" ahora se llama "Personalizar interfaz y herramientas", en el menú y en su ventana: contiene también las opciones del editor y de la voz. Tu configuración no cambia.
- Dictado: los ruidos como (keyboard clicking) ya no se escriben, salvo que lo pidas en las opciones. La velocidad de lectura de las opciones es con la que empieza cada lectura.
- Dictado: di "nueva línea" o "newline" para saltar de línea; las palabras se cambian en las opciones, para cada idioma. Los iconos del altavoz y del micrófono están en rojo mientras funcionan.

### Fixed
- Un plugin instalado o actualizado con el launcher oculto desaparecía tras el reinicio: ahora la aplicación se inicia siempre con los plugins realmente instalados.
- Los archivos abiertos y cerrados en el editor quedaban en memoria hasta cerrar ScreepT, y cada uno dejaba un hilo del sistema y su carpeta en uso.
- Buscar archivos por nombre: cerrar la ventana ahora detiene la lectura de la carpeta.

## 0.9.128 - 2026-12-27

> Iconos nuevos, sonidos nuevos y un mejor corrector italiano, enlaces y nombres más seguros, y ninguna pestaña sin guardar se pierde en silencio

### New
- Iconos renovados en toda la aplicación, de la colección libre Tabler.
- Puppynoid tiene gráficos, música y sonidos nuevos; Snake y la calculadora tienen imágenes nuevas, y la aplicación sonidos nuevos.

### Improved
- Página de inicio: los botones están arriba y siempre visibles. El asistente se abre abajo, crece hasta los botones y luego se desplaza (rueda, RePág, AvPág).
- Corrector italiano: un diccionario mucho más rico, y se reconocen las palabras con apóstrofo (l'amico, dell'acqua).
- Los enlaces de los documentos abren solo páginas, correos y documentos, nunca programas ni carpetas de red.
- Los nombres recibidos en el chat seguro se limpian antes de mostrarse; el relay tiene límites de memoria y empareja bien las reconexiones.
- Las actualizaciones y el reinicio usan el Java con el que funciona ScreepT: no hace falta tener uno instalado en el PC.
- Guía completa en italiano; lista completa de las bibliotecas y sus licencias.

### Fixed
- Al cerrar ScreepT, una pestaña nueva nunca guardada podía perderse sin preguntar.
- Calculadora: con el tema oscuro no se leían los mensajes de error; sus textos también son más claros.
- Puppynoid: la ventana se dibujaba cortada, y el sonido podía parecer activado estando apagado.
- La contraseña del proxy se entrega solo al proxy.
- XML: el formato conserva el texto mixto y los espacios, y un archivo ya no puede leer otros.
- Rutas con espacios dobles, y scripts, enlaces y terminal en Linux y macOS.
- Lenguajes propios: C++ y C# ya no comparten el mismo archivo.

## 0.9.127 - 2026-12-26

> Las ventanas se abren mucho más rápido, un tema claro acompaña al oscuro y desaparecen varias formas de perder una nota o elegir los archivos equivocados

### New
- **ScreepT Light**: el gemelo claro de ScreepT Dark, en Preferencias > Personalizar gráficos > Estilo de la interfaz. El predeterminado no cambia.
- Chat seguro: quien invita elige cuánto dura la invitación, de 10 minutos a 24 horas.

### Improved
- Las ventanas se abren mucho más rápido la primera vez: editor, Creept, preferencias, Image Studio, uso del disco. Minimizado, ScreepT casi no usa el procesador.
- Buscar en archivos: una ventana más clara (qué, dónde, opciones). La búsqueda por nombre responde mientras se lee la carpeta y avisa cuando no encuentra nada.
- "Guardar como" sigue con el archivo nuevo: los siguientes guardados van allí y el primero queda como estaba. Un archivo abierto en otra pestaña no se sobrescribe.
- Eliminar por extensión no distingue mayúsculas: jpg también vale para JPG.
- El convertidor multimedia y la barra inferior del editor se leen mejor; se han traducido los títulos de las ventanas y muchos textos que seguían en inglés.

### Fixed
- Notas rápidas: una nota con ciertos caracteres pegados de la web desaparecía al reiniciar; un archivo de notas ilegible se aparta en lugar de sobrescribirse.
- Portapapeles: un texto que no se podía guardar se perdía al cambiar de archivo.
- Buscar en archivos: los filtros podían incluir u omitir los archivos equivocados.
- Exportar un espacio de trabajo: si ya no existía, se exportaba el elegido antes.
- Archivos zip: un archivo ilegible se omitía sin avisar.
- Chat seguro: quien invita a través de un relay también lo recuerda, y los dos se reencuentran cuando se corta la línea.

## 0.9.126 - 2026-12-26

> Arranca más rápido y es más fácil desde el primer minuto: la página de inicio abre lo que necesitas, menús y opciones hablan claro y se explican las contraseñas incorrectas

### New
- Página de inicio: seis botones para escribir, abrir un archivo, buscar en los archivos, cifrar, abrir tus contraseñas y leer la guía.
- Menú Archivo: nuevo archivo, abrir, guardar y guardar como (Ctrl+O funciona desde cualquier página). Las entradas de configuración están ahora en Preferencias, en Configuración (avanzada).
- Almacén de contraseñas: si aún no tienes ninguno, la ventana explica qué es y cómo crear el primero.

### Improved
- ScreepT y su launcher arrancan mucho más rápido: en nuestro PC de pruebas la ventana está lista en cerca de la mitad de tiempo.
- Launcher: las opciones de inicio muestran solo las importantes, las demás están en las opciones avanzadas; la ventana de requisitos dice claramente si falta algo.
- Creept: antes de descifrar eliges entre una carpeta y "solo hasta cerrar ScreepT"; si falla, el mensaje dice por qué (por ejemplo, contraseña incorrecta) y no queda ninguna carpeta vacía.
- Creept: las frases largas se aceptan como buenas contraseñas; "Password1234" ya no parece segura.
- Opciones: nombres más claros.
- Editor de texto: los archivos nuevos empiezan como texto simple; el campo de contraseña vacío ya no es rojo.

### Fixed
- Los cambios en archivos descifrados solo hasta cerrar ScreepT se perdían al salir sin aviso.
- Editor de texto: la contraseña se podía leer en pantalla al llegar al campo con el teclado.
- Abrir un archivo podía devolver, en el archivo de configuración, las opciones que había al iniciar ScreepT.
- Editor de texto: un archivo que no se puede leer (por ejemplo, bloqueado por otro programa) se comunica, en lugar de abrirse como pestaña vacía.
- Pegar archivos en el árbol pregunta antes de reemplazar los existentes; una copia incompleta se comunica.
- Image Studio: guardar una imagen más pequeña sobre otra más grande dejaba restos de la antigua; al salir se pregunta por las imágenes sin guardar.
- Abrir un archivo con ScreepT en marcha trae su ventana al frente, y tras un fallo ScreepT se abre de nuevo con normalidad.
- Launcher: se abren los archivos con acentos o % en el nombre; se recuerdan el Java elegido a mano y el proxy.
- Launcher: una confirmación podía abrirse detrás de su ventana; "Restablecer" no restauraba el recolector de basura.
- Actualizaciones: si un archivo está en uso puedes reintentar, en lugar de quedarte con una actualización incompleta.
- Plugins: una descarga podía fallar con el PC muy ocupado.
- Los mensajes de varias líneas perdían los saltos de línea.
- La velocidad del lector de texto volvía a 100 en cada inicio.

## 0.9.125 - 2026-12-26

> Archivos más seguros: guardar, renombrar y eliminar ya no puede perder datos, y OneDrive ya no provoca falsas preguntas de "archivo modificado"

### Improved
- Bóveda de contraseñas: rehecha la ventana de los botones amarillos: campos claros, progreso al desbloquear, título y usuario de cada entrada, búsqueda con flechas e Intro.
- Editor de texto: al guardar caracteres que la codificación del archivo no admite, ahora pregunta si usar UTF-8 en lugar de escribir "?".
- Textos secundarios más legibles en todas las ventanas, con tema oscuro y claro; los textos cortados en algunas ventanas (limpieza de metadatos, propiedades del archivo, esquemas de color) ahora se ven completos.
- Al eliminar archivos desde el árbol se indica cuáles no se pudieron eliminar.

### Fixed
- Editor de texto: con OneDrive y programas similares la pregunta "archivo modificado, ¿recargar?" volvía aunque el contenido no hubiera cambiado.
- Editor de texto: un guardado fallido (por ejemplo, con el disco lleno) podía perder el archivo y darse por correcto. Ahora el contenido anterior se conserva hasta que el nuevo está escrito por completo.
- Renombrar un archivo cambiando solo mayúsculas y minúsculas podía eliminarlo en Windows.
- Eliminar por extensión: un elemento vacío en la lista eliminaba todos los archivos; cancelar daba error.
- Eliminar una carpeta ya no sigue enlaces ni uniones hacia otras carpetas.
- Editor de texto: aplicar las opciones apagaba el corrector ortográfico, y las palabras añadidas al diccionario se perdían en cada salida.
- Cerrar la aplicación tras un "guardar todo" fallido ya no pierde en silencio el texto sin guardar.
- Tras varios errores la aplicación dejaba de mostrar los siguientes.

## 0.9.124 - 2026-12-24

> Chat seguro renovado: una sola ventana sencilla para personas y grupos, chats que se pueden eliminar, no leídos conservados y chats que sobreviven a un cambio de dirección

### New
- Chat seguro: clic derecho en un chat para eliminarlo con todo lo que tiene en este PC; en un grupo significa salir de él. Una confirmación dice qué se pierde.
- Chat seguro: los mensajes no leídos aparecen en negrita con un número en la lista, también tras cerrar y abrir el chat; la ventana muestra la última conexión de una persona.
- Chat seguro: en cada acceso un aviso dice dónde están los datos en este PC y advierte de que la misma carpeta contiene también tu clave privada. "¿Qué contiene?" explica archivo por archivo lo que no debes borrar nunca.
- Chat seguro: desde los ajustes puedes exportar una copia de tu clave privada, tras un aviso que explica cómo guardarla de forma segura. La copia sigue protegida por su contraseña.
- Chat seguro: hasta 6 personas o grupos pueden quedarse arriba en la lista, con una estrella. Clic derecho en un chat > Añadir a favoritos.
- Chat seguro: los avisos sobre quién no está disponible dicen cuándo no hay que hacer nada y cuándo hace falta una nueva invitación, con los nombres y también para los grupos. Con un servidor o un relay nunca piden una invitación.
- Chat seguro: la guía también está en italiano, y los mensajes que aparecían en inglés siguen ahora el idioma de la aplicación, también si se cambia con el chat abierto.
- Chat seguro: si cambia la dirección de este PC se te avisa y tus contactos aprenden la nueva por sí solos. Una nueva invitación a alguien que ya conoces continúa el mismo chat, reconocido por su clave.

### Improved
- Chat seguro: personas y grupos en una sola ventana y una sola lista, con botones claros; un único lugar acepta cualquier invitación y las ventanas se abren con el tamaño necesario. Lo que pocos necesitan está en las opciones avanzadas.
- Chat seguro: las solicitudes de entrada y los votos de los grupos siguen visibles arriba hasta que respondes; un grupo siempre dice qué está esperando.
- Chat seguro: un mensaje perdido con una conexión rota se envía de nuevo, nunca dos veces.
- Chat seguro: la guía está reescrita, breve y paso a paso, con qué hacer cuando algo no funciona.
- La guía abierta desde una ventana tiene el botón Maximizar (F11) y es más grande; las imágenes del chat seguro son mayores y más nítidas.

### Fixed
- Chats de grupo: las solicitudes de entrada y de lectura de mensajes anteriores no siempre llegaban a los demás, y a través de un relay los votos no se sumaban.
- Chats de grupo: quien salía y volvía podía quedarse sin leer ni los mensajes antiguos ni los nuevos.
- Editor de texto: al abrir un resultado de la búsqueda en el contenido de los archivos, la línea encontrada podía quedarse flotando sobre las pestañas y el resto de la ventana.
- Editor de texto: con una cadena muy larga en una línea, como en muchos archivos JSON, una selección o un resultado de búsqueda podía dibujar el texto sobre el árbol de archivos.

## 0.9.123 - 2026-12-21

> Novedad: unir PDF puede escribir el nombre del archivo en cada página y tomar carpetas enteras; guías animadas para el chat seguro

### New
- Editor PDF, Unir: puede escribir el nombre del archivo de origen en cada página del resultado, arriba o abajo y a la izquierda, centrado o a la derecha (iconos como en Word en la ventana de unión).
- Editor PDF, Unir: Añadir... también acepta carpetas y toma todos los PDF encontrados, con opción de incluir las subcarpetas. Un PDF que ya está en la lista nunca se añade dos veces.

### Improved
- Chat seguro: la guía se abre sola la primera vez que abres el chat y su sección empieza ahora con cuatro guías animadas hechas con capturas reales (contacto único, grupo, relay, SCPT Link Server).
- El visor de la guía ahora reproduce imágenes GIF animadas.

## 0.9.122 - 2026-12-21

> Corregido: bloqueo al iniciar en Linux y macOS cuando había una actualización disponible

### Fixed
- El inicio ya no se queda parado en el cargador (98-99 %) en Linux y macOS cuando hay una actualización de ScreepT o de un plugin, o no se puede contactar con el servidor de actualizaciones: la comprobación al inicio ya no bloquea el hilo de la ventana.

## 0.9.121 - 2026-12-20

> Novedades: SCPT Link Server opcional para el chat (se elige por chat), una sección de privacidad y mensajes que esperan a los contactos sin conexión

### New
- Chat seguro, SCPT Link Server (opcional): para cada chat eliges entre “Solo directo (peer to peer)”, el predeterminado, y “También a través del SCPT Link Server”. La opción incluye una explicación clara de lo que implica (cuándo funciona, qué ve el servidor, cuánto tiempo quedan los datos) y un icono de aviso cuando el servidor está activo. El servidor de este sitio ya está puesto en Ajustes; no se le envía nada hasta que un chat lo usa. El servidor reenvía mensajes cifrados y nunca los lee; tu dirección de red se guarda solo sellada, legible solo por quien autorices, y se olvida tras unos 10 minutos.
- Chat seguro: un nombre de usuario opcional (3-24 caracteres, el primero que llega lo obtiene) permite que los contactos autorizados te encuentren mediante el servidor. El nombre se comprueba con el servidor al guardar los ajustes.
- Chat seguro: un mensaje a un contacto sin conexión espera en este PC, se muestra atenuado con una franja naranja y “Aún no enviado”, y se conserva (cifrado) aunque cierres ScreepT; sale cuando el contacto está en línea.
- Ayuda > Política de privacidad abre la política del sitio web, y la guía tiene una nueva sección, “Privacidad: qué sale de tu PC”.

### Improved
- Chat seguro: el título de la ventana muestra tu nombre público y la barra de estado avisa cuando un contacto cambia el suyo. El nombre nuevo también se actualiza al instante en el servidor.
- Chat seguro: los archivos recibidos cuentan como no leídos, igual que los mensajes del chat abierto mientras la ventana está detrás de otras.
- Chat seguro: las conversaciones guardadas se escriben en disco cada 30 segundos, así un fallo casi no pierde nada.

## 0.9.120 - 2026-12-19

> Novedades: nombre e imagen en el chat, notificaciones, borrar mensajes, varios plugins a la vez

### New
- Chat seguro, Mi perfil: elige el nombre y la imagen que ven tus contactos. La imagen puede pesar hasta 1 MB; una más grande se comprime sola a JPEG y se usa la comprimida. Tus contactos se actualizan solos, salvo que los hayas renombrado (deja vacío el nombre en Detalles para volver a seguir el suyo).
- Chat seguro, notificaciones: con la ventana en segundo plano el botón de la barra parpadea y una pequeña ventana muestra quién escribió; un punto rojo en el icono marca los mensajes sin leer. Se desactivan en Ajustes.
- Chat seguro: la casilla “Siempre visible” mantiene la ventana sobre las demás.
- Chat seguro: puedes borrar tus mensajes, solo para ti o para todos (en textos, y solo mientras el contacto está en línea).
- Gestor de plugins: una casilla en cada fila y “Aplicar seleccionados” instalan, actualizan y quitan varios plugins a la vez. Cada plugin se hace por separado: el que falle se avisa y los demás continúan. Los cambios valen desde el próximo inicio.

## 0.9.119 - 2026-12-19

> Novedades: chat de grupo, un chat que se explica solo y se parece a ScreepT, una parada de emergencia, un inicio más rápido y sólido

### New
- Chat seguro, grupos (beta): hasta 8 personas, extremo a extremo, sin servidor intermedio. El botón "Grupos..." del chat crea un grupo, invita por texto o código QR, y se entra a través de cualquier miembro. Cada cambio del grupo (quién entra, quién sale, cambios de clave) es un evento firmado, así que todos los miembros ven el mismo grupo. Quien entra puede pedir los mensajes anteriores: hace falta que lo acepte la mitad de los miembros; las peticiones posteriores requieren hasta 4 aprobaciones. Quien desmarca "Conservar este chat" sale del grupo y pierde los mensajes, y volver requiere la mitad de los miembros. Un grupo puede usar un relay (Detalles > relay) para llegar a miembros que nunca están conectados a la vez: guarda solo eventos firmados, nunca claves, pero es TCP simple, así que ve quién le habla.
- Las firmas de grupo son poscuánticas: ECDSA P-256 y ML-DSA-65 (FIPS 204) juntas, y ambas deben ser válidas. ML-DSA está escrito dentro de ScreepT, sin nuevas bibliotecas, y verificado con los vectores de prueba oficiales de NIST; nadie más lo ha revisado.
- Un botón "?" en el chat abre la nueva sección de la guía "Chat seguro: cómo funciona el cifrado y cómo usarlo", también en la guía y en el README.
- Parada de emergencia: mantén pulsado Ctrl+Shift+Alt y pulsa F4 cuatro veces en 3 segundos para pedir a ScreepT que se cierre. Un pequeño vigilante separado muestra la pregunta con el estilo de la app y termina el proceso si confirmas.

### Improved
- El chat tiene un aspecto propio, más cercano a la página de inicio: tarjetas planas con una franja lateral en el lado de quien escribió, acento menta, avatares en cuadrados redondeados, menos parecido a un mensajero.
- Mensajes como "hay que estar en línea para recibir archivos" aparecen como una banda de color abajo (rojo para errores, ámbar para avisos, verde para hecho) que desaparece sola o con su cruz, con colores mezclados con el tema para que se lean en cualquier apariencia.
- Adjuntos: si el contacto no está en línea, ScreepT lo dice antes de abrir el selector de archivos, no después de que hayas elegido uno.
- Contactos del chat: menú con clic derecho con Detalles y Eliminar contacto, cursor de mano en botones y cursor de texto en los campos, y un contacto que cambia de IP se reconecta solo.
- La herramienta que elegiste para el inicio (Editor de archivos y similares) se carga antes de que aparezca la página de inicio; las ventanas ya no se muestran sin estilo por un instante al abrirse.
- El inicio en Linux y Mac es más sólido: una comprobación accesoria que falla ya no bloquea el arranque.
- LogSearch: los campos de fecha muestran el formato con horas, minutos y segundos, y el filtro los respeta.
- Editor de archivos: las pestañas con PDF o imágenes se recargan cuando el archivo cambia en disco, y el editor va más rápido con muchos archivos abiertos.

### Fixed
- El cursor de "cargando" podía quedarse en pantalla después de abrir el Crypter.

## 0.9.118 - 2026-12-18

> Novedades: chat seguro punto a punto (post-cuántico), formas y velocidades de animación en Image Studio, un Crypter con seis modos

### New
- Chat seguro (beta), en Various: dos personas hablan directamente, de extremo a extremo, sin ningún servidor en medio. El primer contacto es una invitación (texto o código QR) con un número de seguridad que comparar; después el contacto se recuerda y se reconecta solo. El handshake combina X25519 y ML-KEM-768 (post-cuántico). Los textos pueden llevar **negrita**, *cursiva* y `código`, y un texto escrito mientras el otro está desconectado se envía cuando vuelve. Funciona en la misma red, por IPv6, con UPnP, o a través de un relay propio (`scpt crypt relay`) y un proxy SOCKS5 opcional. Los contactos se guardan sellados con tu clave en la carpeta de claves; las conversaciones solo en memoria. No ha sido revisado por terceros.
- CreepT > Keys... abre por sí sola la ventana de tu par de claves y contactos, no solo desde el Crypter.

### Improved
- Seis modos para elegir: Seguro AES-256, Seguro AES-128, Maximum, Ultra, Claves públicas y Personalizado. La imagen clave es ahora una opción de los modos con contraseña («Con imagen clave»), y los modos Legacy aparecen solo cuando hay un archivo antiguo que abrir. Solo abren archivos antiguos y lo avisan al elegirlos.
- Los archivos cifrados llevan un key commitment: un archivo se abre con una sola clave, y una contraseña incorrecta se rechaza antes de descifrar nada. Los archivos cifrados con esta versión no se abren en la 0.9.117 ni anteriores; los de versiones anteriores siguen abriéndose.
- Las carpetas cifradas archivo por archivo, y los zips de archivos cifrados, recuerdan nombres y número de archivos: los archivos renombrados o intercambiados vuelven con su nombre original, y los que faltan o sobran se avisan.
- Al cifrar una carpeta, un aviso señala los enlaces que llevan fuera de ella: lo que apuntan también se cifraría.
- Los archivos del programa que no son los firmados, o sin firma, detienen ScreepT al iniciar y detienen la instalación de una actualización, sin «continuar de todos modos». Las compilaciones del autor arrancan con la variable de entorno SCREEPT_DEV.
- El modo Claves públicas ahora es post-cuántico: los nuevos pares de claves combinan X25519 con ML-KEM-768 (el estándar post-cuántico del NIST, FIPS 203), y después AES-256-GCM y ChaCha20-Poly1305 como antes. Dónde: Crypter, modo Claves públicas, botón Keys... Las claves nuevas son híbridas por sí solas. Las claves hechas por versiones anteriores muestran "Post-quantum protection: off" y un botón Add post-quantum protection: crea una nueva clave pública para dar a quien te envía archivos; los archivos ya recibidos se siguen abriendo y una copia con fecha del archivo de claves anterior queda en la misma carpeta. Un archivo es híbrido solo si todos sus destinatarios tienen una clave post-cuántica (la ventana lo avisa antes de cifrar). Los archivos y claves con la parte post-cuántica no se abren en la 0.9.117 ni anteriores. Los modos con contraseña no necesitan nada: solo usan criptografía simétrica.
- Image Studio, animaciones: cada sección puede tener su propia forma (coseno, seno, lineal, escalones, hipérbola, raíz, cuadrado, diente de sierra) y velocidad (de x 1/4 a x 4), con un pequeño gráfico de cómo se mueve el efecto a lo largo del ciclo. En Psicodelia la forma es la velocidad del giro.
- Image Studio, exportar: junto a Exportar, una lista elige Imagen o Animación. La ventana de animación muestra una casilla por sección, marcada donde hay algo configurado, con el tamaño estimado del archivo. El botón Exportar animación ya no está: no hace falta tener una animación activa para exportarla.
- Image Studio, Psicodelia: el antiguo control Strength ahora se llama Opacity, y un nuevo control Distortion reduce cada distorsión (forma, curvatura, torsión, ondas, zoom, RGB split) desde su máximo: al 10 % tienen una décima parte de su tamaño.
- Image Studio, vista previa: una lista Rápida / Equilibrada / Nítida decide cuándo y con qué detalle llega el primer vistazo. Con imágenes grandes cada cambio muestra enseguida un borrador y luego la imagen completa; el tamaño del archivo se estima solo cuando la imagen está lista.

### Fixed
- Un cifrado interrumpido podía dejar un archivo truncado que parecía cifrado. Ahora el resultado recibe su nombre solo cuando está completo.
- Los datos ocultos en una imagen dejaban marcas visibles al comparar varias imágenes hechas con la misma contraseña. Las imágenes hechas con versiones anteriores siguen abriéndose.
- En Image Studio la animación se detenía al mostrar la imagen a pantalla completa. Ahora sigue moviéndose.

## 0.9.117 - 2026-12-16

> Correcciones: notas de la versión tras una actualización, plugins en la verificación de autenticidad, el botón Vault en su sitio

### Improved
- El botón Vault está junto al campo de contraseña, al lado del generador de contraseñas, en el Crypter y en el File Editor. Ya no está dentro del generador.
- Cuando la lista de plugins se rechaza porque no está firmada, el mensaje lo dice.

### Fixed
- Las notas de una versión nueva no se mostraban después de actualizar. Ahora aparecen una vez, tras la comprobación de actualizaciones al inicio.
- Las bibliotecas instaladas por los plugins hacían que la aplicación figurara como alterada en la verificación de autenticidad. Ahora se listan aparte.

## 0.9.116 - 2026-12-16

> Nuevo: una bóveda de contraseñas, un visor de documentos, un reproductor multimedia más completo y actualizaciones firmadas

### New
- Bóveda de contraseñas (Herramientas, Alt+Shift+V): accesos, contraseñas, notas e imágenes clave en una bóveda cifrada que se abre con una frase maestra, con exportación e importación. Los campos de contraseña tienen un botón para rellenarlos desde ella.
- Visor office (Herramientas, Alt+Shift+F, o como pestaña del editor): lee docx, odt, xlsx y ods, edita csv y tsv. Ajuste de línea para los documentos.
- Reproductor multimedia: cola, repetición, velocidad, controles en pantalla completa, volumen con la rueda del ratón y exportación de una sección elegida con un deslizador de rango.
- Las actualizaciones automáticas se instalan solo si están firmadas por el autor de ScreepT.
- Ayuda > Verificar que esta copia es auténtica: compara los archivos del programa con la lista firmada por el autor, para detectar archivos alterados o dañados.

### Improved
- El generador de contraseñas abierto desde la bóveda, el editor de archivos o el Crypter tiene un botón Insertar que rellena el campo.
- Crypter: los archivos descifrados temporales se guardan en tu carpeta de datos privada y no en el Escritorio, y se sobrescriben antes de eliminarse.
- Nuevos atajos: Reproductor multimedia Alt+Shift+A, Conversor multimedia Alt+Shift+B, Uso de disco Alt+Shift+G. Nuevos iconos para LogSearch, la bóveda de contraseñas y Key Image Vault.

### Fixed
- Crypter: una operación con varios archivos podía darse por correcta aunque algunos fallaran. Ahora se listan los archivos fallidos.
- No funcionaba la importación de una imagen clave que no fuera PNG.
- Las notas de la versión podían mostrarse de nuevo para una versión anterior a la última vista.

## 0.9.115 - 2026-12-16

> Nuevo: una nota de seguridad para cada modo del Crypter, los archivos generados a mano y un uso de disco que se actualiza solo

### New
- Crypter: cada modo tiene una nota de seguridad de 1 a 10 (capas de cifrado, hash de la contraseña, imagen clave, ocultar en una imagen). Los modos van del más fuerte al más débil, una contraseña débil baja la nota y la pestaña Guía explica la escala.
- Crypter: nueva pestaña Archivos generados con las carpetas creadas por Creept y DeCreept en esta sesión. Clic derecho para abrir un archivo descifrado en ScreepT o su carpeta como espacio de trabajo, o para abrir descifrado en el editor de archivos un .scpt protegido con contraseña (al guardar se vuelve a cifrar). Desde ahí los archivos se arrastran a las dos listas.
- Uso de disco: los archivos y carpetas creados o eliminados se detectan con la ventana abierta, y una barra arriba muestra el espacio usado y libre de cada disco.
- Un botón junto al campo de contraseña, en el Crypter y en el editor de archivos, abre el generador de contraseñas.

### Improved
- Crypter: listas separadas para los archivos a cifrar (izquierda) y a descifrar (derecha); guía, salida, diccionario de imágenes, vista previa y log son pestañas en el centro.
- Crypter: al terminar, los resultados se ven en ScreepT, sin abrir el explorador de archivos. Creept recuerda la última carpeta de destino, DeCreept nunca. Ya no hay aviso por cada archivo añadido.
- Uso de disco: progreso del análisis y porcentajes de carpetas más claros.

### Fixed
- Abrir un diálogo de archivos podía dejar el tema oscuro aplicado a medias.
- Al editar en el editor de archivos un archivo cifrado con saltos de línea de Windows, las líneas podían partirse al guardar.

## 0.9.114 - 2026-12-16

> Mejorado: pregunta compacta antes de instalar una actualización

### Improved
- La pregunta sobre hacer una copia de la instalación actual antes de actualizar ahora es compacta y de varias líneas, en lugar de una línea tan ancha como la pantalla.

## 0.9.113 - 2026-12-15

> Corregido: las actualizaciones y las descargas de plugins ya no se quedan en el 100%

### Improved
- Las ventanas de descarga muestran el progreso real: texto "Downloading..." y una barra que sigue los bytes recibidos, nunca al 100% antes de terminar el archivo.
- Las conexiones con el servidor de actualizaciones se rinden a los 30 segundos en lugar de esperar para siempre (VPN, proxy).

### Fixed
- Al actualizar ScreepT o un plugin, a veces se quedaba en el 100% hasta cerrar a mano la ventana de progreso.
- Una descarga fallida o interrumpida se notifica como error y se elimina el archivo parcial, en lugar de parecer completada.
- Al instalar un plugin cuyo checksum no se puede verificar: "No" ahora cancela la instalación y "Sí" la realiza (era al revés).
- Un archivo de plugin recién comprobado podía quedar bloqueado en Windows y no se podía sustituir al actualizar.
- Los mensajes "servidor no accesible" y "actualizaciones no disponibles" vuelven a mostrarse al descargar una actualización.

## 0.9.112 - 2026-12-13

> Novedad: anima tus imágenes y expórtalas como GIF o vídeo

### New
- Image Studio: Animar en Recorte, Ajustes, Efectos, Filtros, Psicodelia, Girar y voltear, Borde y texto, con vista previa en vivo.
- Image Studio: Exportar animación guarda un GIF, o un vídeo (MP4, MKV, MOV, WebM, AVI) con el plugin de formatos multimedia y FFmpeg. Elige animaciones, duración, fotogramas por segundo y tamaño, y mira el peso estimado.
- Image Studio: arrastra el panel lateral para ensancharlo, pliégalo en una franja y vuelve a abrirlo.

### Improved
- Al guardar o exportar sobre un archivo existente puedes sobrescribirlo, usar un nombre numerado nuevo o cancelar.
- Las advertencias de un plugin se muestran antes de descargarlo o actualizarlo.

### Fixed
- Reproductor: los vídeos grandes ya no se quedan en una imagen fija mientras suena el audio (actualiza el plugin de formatos multimedia a la 1.0.1).
- Image Studio: las listas y los campos ya no se cortan en el panel lateral.
- Image Studio: exportar y guardar ya no responden "archivo no encontrado" con un nombre nuevo.
- Modo oscuro: los textos ya no se oscurecen tras abrir una vista HTML.

## 0.9.111 - 2026-12-13

> Novedad: un reproductor y un convertidor multimedia por lotes

### New
- Reproductor multimedia (Herramientas > Reproductor multimedia, o como pestaña del editor de archivos): reproducir, pausa, avance, volumen, pantalla completa, arrastrar y soltar.
- Convertidor multimedia: uno o varios archivos a otro formato, con progreso y cancelación; los originales nunca se sobrescriben.
- Incluidos: los formatos que conoce Java (WAV, AIFF, AU, MIDI, GIF animado e imágenes comunes).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC y más llegan con el plugin Formatos multimedia (FFmpeg), publicado aparte.

## 0.9.110 - 2026-12-13

> Psicodelia y deshacer/rehacer en Image Studio, una barra de herramientas que sigue la pestaña activa y el OCR funcionando de nuevo

### New
- Image Studio: sección Psicodelia (modos Classic y Nerd): caleidoscopio, mandala infinito, túnel, vórtice, líquido, burbujas de cristal y pliegues fractales, con controles en vivo, Animar y Sorpréndeme.
- Image Studio: deshacer y rehacer los cambios (Ctrl+Z, Ctrl+Y o Ctrl+Shift+Z, y dos botones).

### Improved
- Editor: la barra de herramientas sigue la pestaña activa: en las pestañas de visor quedan solo las funciones que sirven allí, e Imagen a texto y PDF a texto parten del archivo mostrado.
- Image Studio: filtros más rápidos.

### Fixed
- Imagen a texto y PDF a texto (OCR) no funcionaban.
- Menú Plugins: se rellena antes de abrirse.
- Las pestañas de visor ya no muestran la franja de números de línea.

## 0.9.109 - 2026-12-13

> Buscar y reemplazar en una sola herramienta con los resultados a la vista en el mapa y un historial en pestañas, un CreepT más ordenado, un LogSearch más completo y solo tamaños de carpetas en el uso del disco

### New
- Uso del disco: «Solo tamaños de carpetas», solo el árbol con el tamaño de cada carpeta y subcarpeta.
- Uso del disco: una carpeta que contiene otras ya analizadas reutiliza sus tamaños; una ya incluida se muestra en el árbol.
- Editor: Buscar y reemplazar en el archivo actual, en una sola herramienta: cada coincidencia se resalta en el mapa del documento, que se abre solo. Las líneas con coincidencias se colorean en el mapa y las marcas laterales muestran dónde están en todo el archivo: un clic lleva allí.
- Editor: «Mostrar resultados en el panel» enumera las coincidencias del documento actual o de todos los abiertos, agrupadas por archivo bajo el editor; un clic lleva al punto. Sustituye la ventana Buscar todo.
- LogSearch: selección libre de texto con el ratón (parte de una línea o varias, doble clic para la palabra), sobre las líneas resaltadas; Ctrl+C copia el texto seleccionado.
- LogSearch: clic derecho en la selección para buscarla, excluir las líneas que la contienen o darle una etiqueta de color (6 colores, en ambas vistas).
- LogSearch: copiar las líneas con sus números.
- LogSearch: búsquedas recientes con la flecha abajo o un clic en la lupa.
- Editor: cada búsqueda mostrada en el panel de resultados queda como pestaña: puedes fijarla, renombrarla o cerrarla para tener varios resultados a mano. El historial dura mientras ScreepT está abierto: sus archivos temporales se borran al salir y los resultados de documentos descifrados nunca se escriben en el disco.

### Improved
- Actualizadas las bibliotecas de terceros con problemas de seguridad conocidos (jsoup, Rhino).
- CreepT: panel más claro y compacto: secciones con título, Creept a la izquierda y DeCreept a la derecha con lo que falta en cada uno, paneles laterales en recuadros, colores que siguen el tema elegido.
- Editor: el mapa del documento abierto por una búsqueda se cierra con la ventana de búsqueda o con el panel de resultados; un mapa abierto por ti permanece.

## 0.9.108 - 2026-12-11

> Uso del disco muestra en segundos qué llena tus discos, ScreepT habla tu idioma y el editor se adapta a cualquier ancho de ventana

### New
- Uso del disco (Herramientas > Uso del disco): los archivos más pesados de las carpetas o discos elegidos mientras avanza el análisis, el espacio por tipo de archivo, las carpetas por tamaño, búsqueda por nombre y eliminación definitiva de los archivos seleccionados. Las carpetas también se añaden arrastrándolas.
- Velocidades de Uso del disco: Básica, Equilibrada, Rápida y Ultra. Con derechos de administrador Ultra lee discos NTFS enteros directamente de la MFT: un C: completo en unos 6 segundos, incluso con el disco en frío. Velocidad de análisis actual, última, media y máxima, en archivos/s o bytes/s.
- Ocultar en una imagen: los datos demasiado grandes para la imagen pueden repartirse, previa confirmación, en varias copias de ella (todas son necesarias para recuperarlos).
- Selector de idioma en el launcher: se abre con el idioma elegido en ScreepT y la elección vale para ambos.
- La licencia y las condiciones de uso se muestran en el idioma elegido (prevalece el texto en inglés), con la elección de idioma en la ventana de aceptación.
- Notas de versión en el idioma elegido, desde la versión 0.9.98.
- Barra del árbol de archivos: menús de espacio de trabajo, orden y vista, bloqueo y filtro. Por defecto los archivos más recientes aparecen primero.
- Ctrl +, Ctrl - y Ctrl 0 cambian el zoom del editor.

### Improved
- El File Editor se adapta al ancho de la ventana: las barras pasan a otra línea en lugar de cortarse.
- En ventanas estrechas los detalles de memoria y Java de la barra de menús se ocultan y vuelven en cuanto caben.
- Traducidos muchos más textos de la interfaz y del launcher.
- El tamaño de la interfaz es Small por defecto, también para quien seguía en Medium. Mini, Big, XXL y Custom se mantienen.
- "Remove spaces" pasa a Ctrl+Alt+-.

### Fixed
- Los textos en chino ya no muestran una barra invertida de más.
- Opciones del launcher: los botones ya no se superponen en los idiomas más largos.
- Árbol de archivos: las carpetas abiertas y la selección se restauran correctamente.
- Sin marca en los archivos sin salto de línea final ni en la línea del BOM.

## 0.9.107 - 2026-12-10
> Ayuda donde estás: un "?" que abre justo la página adecuada de la guía, un how-to para cada comando scpt y claves públicas más claras

### New
- Un "?" azul junto a la chincheta (o F1) abre la parte de la guía sobre la página en la que estás; las ventanas de herramientas tienen el suyo. Esc lo cierra.
- How-to de la línea de comandos: una página para cada comando scpt, con opciones y ejemplos que puedes copiar; desde Help > Command line (scpt) o el "?" de la Shell.
- Claves públicas: "Restaurar desde copia..." devuelve a su sitio una clave privada guardada en copia de seguridad, "Abrir en el sistema de archivos" muestra su carpeta y un recuadro explica cómo mantenerla a salvo.

### Improved
- CreepT: primero eliges el modo y después aparece solo lo que necesita: "Keys..." con Public keys, sin contraseña para la key image sola, "Key password" para abrir los archivos que te han enviado.
- La ventana Keys tiene tres pasos y dice quién podrá abrir el próximo archivo; se puede marcar a varias personas.
- Campo de contraseña de CreepT legible con el tema oscuro y con el claro; la línea de fortaleza habla como el Password Generator, Mr. Robot incluido.
- Traducción al italiano del Password Generator, del Hash Checker, de las líneas de estado de CreepT y de los mensajes de Keys.
- Key Image Generator: tipos de imagen legibles, textos más claros. Image Studio: "Before" ahora es "Original". Los botones de la línea de comandos dicen qué cambian en el PATH.

### Fixed
- Cabecera de la Shell: "Interactivo" ya no se superpone a la lista y, en modo interactivo, los botones permanecen juntos a la izquierda.
- Search in files: sus etiquetas siguen el idioma de ScreepT, no el de Java.
- Textos cortados en Image Studio, en el Hash Checker y en los botones de CreepT.
- scpt hash -c lee los archivos de checksum guardados por PowerShell (UTF-16); el ejemplo de scpt log --help tiene sus argumentos en el orden correcto.

## 0.9.106 - 2026-12-08
> El editor se hace mayor: cursores múltiples, macros con nombre, impresión, tus propios lenguajes, marcadores y atajos que puedes cambiar

### New
- Cursores múltiples: Ctrl+Shift+click añade un cursor; escribir, pegar, Backspace, Delete, Enter y las flechas actúan en todos, Esc vuelve a uno solo. Alt+N selecciona la siguiente aparición de la palabra seleccionada, para que puedas escribir en todas a la vez (un solo Ctrl+Z lo deshace).
- Macros con nombre: Ctrl+F9 graba, F9 reproduce la última; Text > Macros... las guarda con un nombre, reproduce una N veces (un solo Ctrl+Z lo deshace), le asigna una tecla o la elimina.
- Text > Insert numbers...: 1, 2, 3... (primer número, incremento, líneas por número, base 10/16/8/2, ceros a la izquierda) en una selección en columna (Alt+arrastrar), en los cursores o en las líneas seleccionadas.
- Impresión: Ctrl+P (o Text > Print...) imprime en una impresora o en PDF, negro sobre blanco con los colores del lenguaje, también con el tema oscuro.
- Lenguajes de usuario: Text > User languages... define tu propio lenguaje (extensiones, dos grupos de palabras clave, comentarios de línea y de bloque, cadenas); los archivos con esas extensiones se abren con él, Apply to this tab lo usa en el texto actual.
- Marcadores: un clic en el margen o Ctrl+F2 marca una línea con una bandera azul, F2 / Shift+F2 saltan al siguiente / anterior.
- Buscar todo: la ventana Find muestra cada coincidencia con su línea; doble clic o Enter lleva hasta ella. Ir al símbolo: Ctrl+Shift+O muestra las funciones, clases y títulos del archivo.
- Text > Keyboard shortcuts...: cambia las teclas de las acciones del editor; se conservan tras reiniciar.

### Fixed
- Tipos de archivo: .asm se abría como ensamblador 6502, .json como JSON con comentarios y .yml como Dockerfile; ahora 6502 es .a65, JSON con comentarios es .jsonc y Dockerfile es .dockerfile (o el archivo llamado Dockerfile)
- Ctrl+Del (borrar texto) también eliminaba el resto de la línea en el editor
- Copiar y pegar: cuando otro programa mantenía ocupado el portapapeles, la copia podía fallar con un error; ahora lo reintenta durante un momento

## 0.9.105 - 2026-12-07
> Una línea de comandos para ScreepT: scpt <tool> busca en archivos y logs, cifra, edita imágenes y crea contraseñas desde cualquier terminal; el arranque al iniciar sesión ya funciona en Linux y macOS

### New
- Línea de comandos: scpt <tool> [options] ejecuta las herramientas de ScreepT desde cualquier terminal, sin abrir la ventana. scpt --help muestra las herramientas, scpt <tool> --help explica una. Herramientas disponibles por ahora: scpt search (búsqueda en archivos, el motor de Search in files), scpt log (búsqueda en un archivo de log enorme por palabras, nivel y días, el motor de LogSearch), scpt pass (contraseñas aleatorias y fortaleza de contraseñas), scpt crypt (cifra y descifra con el motor del Crypter: contraseña escrita en un prompt oculto, nunca en el comando; claves públicas, key image, ocultar en una imagen), scpt image (edita, convierte y limpia imágenes con el motor de Image Studio: redimensionado, filtros, eliminación de metadatos sin pérdida de calidad), scpt hash (md5, sha1, sha256, sha512 en el formato de sha256sum, con verificación), scpt text (conversiones de mayúsculas/minúsculas y de identificadores, base64), scpt path. Guía: 2.18.
- Añade scpt al PATH desde la shell: el nuevo botón de consola en la cabecera de la ventana de la shell (y del panel de la shell) abre la ventana Command line con Add to PATH, Update PATH, Remove from PATH y la guía. Lo mismo desde un terminal: scpt path add|remove|status. Windows: PATH de usuario (sin permisos de administrador); Linux y macOS: ~/.local/bin/scpt. Los terminales de ScreepT ya tienen scpt.

### Improved
- screept-search ahora es scpt search (los lanzadores screept-search.bat y screept-search.sh se sustituyen por bin/scpt.bat y bin/scpt).

### Fixed
- Arranque al iniciar sesión en Linux y macOS: ScreepT ahora arranca mediante su propio ScreepT.sh con una entrada de tu usuario (carpeta autostart o LaunchAgent), sin necesidad de permisos de administrador; antes intentaba escribir en /etc/init.d, lo que no hace nada en un escritorio
- Comprimir en zip una carpeta (herramientas de actualización, publicación): una carpeta vacía dejaba el archivo zip bloqueado en Windows, y la ventana de progreso podía bloquear la herramienta de vez en cuando

## 0.9.104 - 2026-12-06
> Plantillas al alcance de la mano: Ctrl+T abre un panel con búsqueda junto al cursor, Ctrl+Shift+T guarda la selección como plantilla

### New
- Panel Templates: [Ctrl + T], el botón Templates o clic derecho > Insert template abre un panel junto al cursor. Escribe para filtrar (nombre, iniciales o texto), flechas para moverte, Enter o clic para insertar. Una vista previa muestra la plantilla, las usadas más recientemente aparecen primero.
- [Ctrl + Shift + T] o clic derecho > Save selection as template: escribe un nombre, pulsa Enter. Renombra (F2), elimina, edita en una pestaña, importa un archivo y abre la carpeta desde el mismo panel, sin cuadros de diálogo.
- Variables de plantilla: ${cursor} coloca el cursor, ${selection} envuelve el texto seleccionado, además de ${clipboard}, ${date}, ${time}, ${datetime}, ${file} y ${user}. Las líneas insertadas conservan la sangría de la línea.
- Palabras de atajo: escribe por ejemplo "html", pulsa [Ctrl + T] y Enter sustituye la palabra por la plantilla correspondiente.

### Improved
- La antigua ventana de gestión de Templates se sustituye por el nuevo panel.
- La guía italiana está al día con la inglesa.
- Registro de logs más rápido y entrañas más ligeras: código sin usar eliminado de las bibliotecas comunes, traducción de la interfaz dividida en partes más pequeñas y totalmente probadas.

### Fixed
- Gestión de Esc en las pequeñas ventanas emergentes: soltar cualquier tecla las cerraba, ahora solo lo hace Esc.
- La ventana emergente de vista previa CRLF del editor podía cerrarse sola al mover el ratón, y dejaba listeners atrás en cada apertura.
- Duplicar la última línea de un archivo producía "abcabc"; duplicar hacia arriba varias líneas seleccionadas las insertaba dentro de la selección.
- Los iconos transparentes se volvían negros en algunos cuadros de diálogo.
- Al arrastrar la ventana de progreso de la actualización se ignoraba el segundo monitor.
- Vigilancia de archivos: archivos nuevos notificados varias veces, eliminaciones en la carpeta del Key Image Vault ignoradas, cierre inesperado cuando falta la carpeta vigilada.
- La búsqueda por nombre de archivo se detenía en las carpetas ilegibles; los archivos de configuración con comentarios perdían al guardarse las claves recién añadidas.
- Información de hardware: memoria de la GPU con decimales mostrada mal; sistemas x86_64 detectados como de 32 bits.
- El archivo de log del actualizador independiente se escribía con el juego de caracteres del sistema en vez de UTF-8; mensajes perdidos cuando fallaba el logger.
- Ayuda de opciones: al pasar de una opción con la ficha abierta a otra, la nueva ficha podía quedarse cerrada.
- Propiedades de archivo: el hash de algunos archivos salía truncado, las imágenes enormes desbordaban el tamaño, las fechas futuras mostraban "now".
- Cuadro de diálogo Find: la casilla "Mark All" no mostraba el estado inicial real.
- Colores de sintaxis: la negrita/cursiva elegidas para un estilo sin fuente propia se perdían sin aviso.
- Selección en columna (rectangular): al reemplazar una selección normal se eliminaba el texto equivocado, y sin nada seleccionado se producía un error.
- Gestor de plugins: cerrar la ventana mientras se instalaba un plugin la cerraba igualmente (la pregunta llegaba después); la columna "Description" se titulaba "DeScreepTion"; la cabecera de la tabla podía fallar al reconstruir la lista en la misma tabla.

## 0.9.103 - 2026-12-05
> Alt+F4 tres veces cierra ScreepT incluso cuando está colgado, la ventana principal aparece solo cuando está lista y las marcas de líneas modificadas son exactas en archivos de Windows

### New
- Cierre de emergencia: [Alt + F4] tres veces seguidas cierra ScreepT incluso cuando ya no responde (también en la ventana "No responde" de Windows): antes se eliminan los archivos temporales descifrados. Cuando ScreepT responde, se muestra la pregunta de cierre habitual.
- Una forma oculta de escuchar un tema de arranque totalmente nuevo en la página de inicio (consulta la lista de easter eggs).

### Improved
- Arranque: la ventana principal aparece maximizada solo cuando está lista, con un breve fundido de entrada, en lugar de una ventana pequeña o en blanco durante la carga.
- Marcas de líneas modificadas: después de guardar, las marcas de los cambios guardados siguen visibles, atenuadas, hasta la siguiente edición.
- Más de 140 mensajes de los cuadros de diálogo (Image Studio, Quick Notes, gestor de plugins, árboles de archivos, monitor de archivos, configuración y más) ahora están traducidos a todos los idiomas.
- Ventana principal, menú y arranque divididos en partes más pequeñas con sus propias pruebas: las mismas funciones, menos dependencias ocultas.

### Fixed
- File editor: en archivos con finales de línea de Windows, un espacio escrito al final de una línea marcaba la línea siguiente como nueva y podía añadir una línea vacía al guardar.
- Marcas de líneas modificadas: un cambio entre dos líneas iguales se mostraba como línea nueva, desplazada una línea.
- Búsqueda de archivos: en el nombre del archivo ahora solo * y ? son comodines; puntos, corchetes y otros símbolos se buscan tal cual.
- "Replace spaces with tabs" ya no añade una línea al final del texto.
- Selector de color: el campo HSB desplazaba ligeramente el color (valores redondeados, y una coma decimal en algunos idiomas).
- La parte derecha del título de la ventana acumulaba espacios de más y fallaba con títulos cortos.

## 0.9.102 - 2026-12-05
> El file editor muestra junto a los números de línea lo que ha cambiado desde el último guardado, compara el texto con el archivo guardado en JMeld y formatea código en todos los lenguajes comunes con una sola tecla

### New
- File editor: la columna de números de línea marca las líneas cambiadas desde el último guardado: azul para las líneas modificadas, verde para las nuevas, una marca roja donde se eliminaron líneas. Funciona en todas las pestañas de texto (no en archivos cifrados, visores, modo tail ni archivos de más de 8 MB) y se ejecuta en segundo plano.
- File editor: "Compare with saved file" en el menú del clic derecho y en la barra de herramientas abre JMeld con el archivo en disco y el texto de la pestaña (se muestra cuando está instalado el plugin Code Comparator).
- File editor: el botón Format de la barra de herramientas y Ctrl+Shift+F formatean las líneas seleccionadas, o todo el texto, con un solo deshacer: JSON, XML y HTML, SQL y PL/SQL, Java, JavaScript, C, C#, CSS y los demás lenguajes con llaves, Lua, Bash, Batch, Visual Basic y Delphi; Python, YAML y Markdown reciben una limpieza de espacios y líneas en blanco.
- Un breve sonido de arranque, generado de nuevo en cada inicio (General Options > Startup sound, volumen según el volumen general). Se han eliminado todos los demás sonidos de la aplicación.

### Improved
- Ventana principal, arranque y file editor reescritos en partes más pequeñas y documentadas: las mismas funciones, menos hilos (un hilo de guardado automático en vez de dos) y entradas de menú que nunca se quedan bloqueadas tras un error.
- Cuadros de diálogo: las correcciones de Esc y del foco ahora están activas en todos los cuadros de diálogo de ScreepT; los mensajes informativos ya no muestran un icono de error.
- Crypter: una carpeta entera se marca como fallida cuando falla cualquiera de sus archivos (antes solo contaba el último); el motivo concreto de un error se conserva y se muestra.
- Puppynoid: los sonidos ya no van con retraso respecto al juego, y el ajuste de sonido ya no cambia solo en cada nuevo nivel.

### Fixed
- File editor: "Cerrar todo" después de un "Cancelar" ya no cerraba; con dos paneles, la pregunta de guardado podía guardar la pestaña en primer plano y cerrar la modificada, perdiendo sus cambios.
- File editor: una apertura fallida podía vincular el archivo a la pestaña en primer plano, de modo que un guardado posterior sobrescribía el archivo equivocado; el icono de archivo nunca aparecía en la primera pestaña; el ojo del modo tail se copiaba en todas las pestañas.
- File editor: "Guardar como" con la sobrescritura rechazada mostraba un error en vez de cancelar; la preferencia de sintaxis se guardaba con el valor anterior.
- Configuración: "Save current configuration as default", al cancelarlo, movía igualmente la configuración al archivo predeterminado; la recarga y el restablecimiento de la configuración continuaban tras un error de lectura; el intervalo de guardado automático predeterminado era de 5 milisegundos en vez de 5 minutos; no se podía cargar un archivo de configuración con finales de línea rotos.
- Crypter: los nombres de archivos sin extensión recibían un punto final, y las carpetas con un punto en su ruta obtenían nombres incorrectos; el AES legacy aceptaba una contraseña vacía y cifraba con una clave fija: ahora se rechaza una contraseña vacía al cifrar (los archivos antiguos se siguen abriendo).

## 0.9.101 - 2026-12-05
> LogSearch es hasta 15 veces más rápido, con un nuevo motor de expresiones regulares y una opción Speed de Base a Ultra: de 2 a 6 veces más rápido que klogg en todas las búsquedas que medimos

### New
- LogSearch: lista desplegable Speed en la cabecera (Base, Balanced, Fast, Ultra) para elegir cuánto del PC usa una búsqueda; Ultra usa todos los hilos, hasta 128, para procesadores muy grandes.
- Search in files: en modo Terminal la ventana tiene el botón de maximizar en su barra de título, y el terminal llena la pantalla.

### Improved
- Motor de LogSearch: el texto se busca en todo el bloque leído, 8 bytes cada vez, y solo se comprueban las líneas que lo contienen; las expresiones regulares sin una parte fija se ejecutan en un nuevo motor que lee cada byte una sola vez, y las alternativas como ERROR|WARN buscan cada palabra. Medido en un log de 2 GB: de 4 a 5 GB/s para texto (de 1,6 a 2,3 veces más rápido que antes), de 2 a 5 GB/s para expresiones regulares (hasta 15 veces más rápido), de 2 a 6 veces más rápido que klogg; los resultados son los mismos que antes.
- LogSearch: los hilos se reutilizan entre búsquedas y los búferes de lectura se limitan a un octavo de la memoria, así los procesadores muy grandes no se quedan sin memoria.

### Fixed
- ScreepT se congelaba cuando Search files by name (o un archivo abierto desde una búsqueda) se iniciaba mientras el file editor aún no estaba cargado.

## 0.9.100 - 2026-12-04
> Search in files es más rápido que ripgrep con muchos archivos y con archivos enormes, con un modo terminal dentro de la ventana, progreso y Stop en todas partes y estadísticas de velocidad

### New
- Search in files: "Results in: Window | Terminal". Terminal abre la shell interactiva de ScreepT dentro de la ventana (que crece, y vuelve a encogerse con Window) y ejecuta allí la búsqueda con screept-search; la shell permanece abierta para las siguientes búsquedas (la flecha arriba permite modificar la última, Help muestra todas las opciones).
- Search in files: barra de progreso y Stop también en el terminal; en una consola screept-search muestra una línea de progreso abajo, y Ctrl+C imprime lo encontrado y el porcentaje alcanzado.
- Search in files: estadísticas de velocidad como en LogSearch (media, mediana, mejor, peor, por tipo, búsquedas del terminal incluidas) con un informe HTML para compartir.
- Calculator: modo Compound Interest (Mode > Accessories) con cuatro niveles, gráfico, tabla año por año y sensibilidad.

### Improved
- Motor de Search in files: un archivo grande se divide en partes en las que buscan todos los hilos a la vez, escaneo y recuento de líneas más rápidos, las expresiones regulares se ejecutan solo en las líneas que contienen su parte fija. Medido en 2 GB: un único archivo enorme 1,4 veces más rápido que ripgrep desde la línea de comandos; 120.000 archivos pequeños 1,9 veces más rápido.
- Search in files: el progreso avanza según los datos leídos (fluido también dentro de un archivo grande); una búsqueda detenida indica dónde se paró ("Interrupted at 47% with ...").
- screept-search: ayuda con secciones y ejemplos, --args-file, --no-progress, colores solo en una consola real, arranque más rápido.

### Fixed
- screept-search: los archivos enormes con muchísimas líneas coincidentes podían quedarse sin memoria y ser omitidos sin ningún error; ahora los resultados salen por partes y se informa de cada problema (exit code 2).
- Las estadísticas de velocidad se abrían detrás de la ventana de Search in files.
- Search files by name fallaba cuando el file editor aún no estaba cargado.
- Calculator: conversiones de base y de unidades con números grandes, decimales con coma, texto oscuro en el tema oscuro.

## 0.9.99 - 2026-11-28
> ScreepT es de código abierto (Apache License 2.0), y Search in files se ejecuta desde la línea de comandos a toda velocidad

### New
- ScreepT es de código abierto bajo la Apache License 2.0: puedes usarlo, estudiarlo, modificarlo y compartirlo. Los textos están en LICENSE.txt y NOTICE.txt en la carpeta de ScreepT; el nombre y el logotipo siguen siendo del autor.
- Condiciones de uso: en el primer arranque de esta versión aceptas la nueva "License and Terms of Use" (Help > License las vuelve a mostrar).
- Search in files desde la línea de comandos: screept-search.bat (Linux y macOS: screept-search.sh) en la carpeta de ScreepT busca con todos los núcleos y sin límite de resultados, imprimiendo file:line:column:text; -i, -w, -e (expresión regular), -g (filtro de archivos), -c, -l, --sort y --stats, consulta --help.
- Search in files: Run in terminal ejecuta la misma búsqueda desde la línea de comandos en un terminal de ScreepT, con colores y los totales al final; Enter la vuelve a ejecutar.

### Improved
- El terminal puede ejecutar un programa en lugar de la shell, con su salida en directo y sus colores.

## 0.9.98 - 2026-11-27
> Crypter: claves públicas, ocultar en una imagen, modo Ultra y Argon2id en todas partes

### New
- Crypter: modo "Ultra". La contraseña se convierte en la clave con Argon2id (256 MB de memoria, el estándar moderno) y los datos están protegidos por dos cifrados de familias distintas, AES-256-GCM y ChaCha20-Poly1305, cada uno con su propia clave.
- Crypter: capa ChaCha20-Poly1305 y derivación de clave Argon2id en Options... (Custom).
- Crypter: modo "Claves públicas" para compartir archivos sin compartir una contraseña. Keys... crea tu par de claves (la clave privada se guarda en un archivo protegido por tu contraseña) y conserva las claves públicas de las personas a las que envías archivos; cada una de ellas abre el archivo con su propia contraseña.
- Crypter: oculta los datos cifrados en una imagen ("Ocultar en una imagen" y "Picture..." bajo los controles, se recuerda). El resultado es un PNG de aspecto normal; sin la contraseña nadie puede encontrar los datos. Al descifrar, el PNG se reconoce solo.
- File editor: el cifrado de texto usa el motor autenticado (Argon2id + AES-256-GCM): cuenta la contraseña entera, se detectan las contraseñas erróneas y las modificaciones, se conservan los saltos de línea y el bloque cifrado se puede pegar en cualquier sitio. Los textos cifrados con versiones anteriores se siguen descifrando.

### Improved
- Crypter: dos líneas bajo los controles dicen qué necesitan ahora mismo Crypt y Decrypt (archivos, contraseña, key image, imagen, claves), con lo que todavía falta; para el descifrado leen los archivos seleccionados, así dicen qué archivo necesita la key image o tu clave privada.
- Crypter: los modos Legacy ahora solo descifran archivos antiguos (cifrar con ellos se rechaza, indicando el motivo).
- Crypter: los modos Secure usan Argon2id (64 MB) en lugar de PBKDF2: mucho más difícil de atacar, y los archivos se abren más rápido. Los archivos anteriores se abren como antes.
- Crypter: las contraseñas y las claves se borran de la memoria mucho más a fondo (SHA-2/HMAC/PBKDF2 propios con búferes borrables, se acabaron las copias de la contraseña dejadas por los campos de contraseña).
- Password generator: sugiere 20 caracteres; solo los modos Legacy están limitados a 16.

### Fixed
- Crypter: "Zip of encrypted files" ahora conserva las carpetas vacías.
- Crypter: un archivo de carpeta dañado (.dir.scpt) muestra el error real y nunca deja archivos atrás.
- Crypter: en una instalación nueva (todavía sin carpeta del diccionario de key image) se escribía un error en el log cada segundo.
