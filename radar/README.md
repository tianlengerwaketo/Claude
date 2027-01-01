# Aviso de Radares (prototipo)

App Android + Android Auto que avisa distancia y tiempo hasta el próximo radar fijo en Argentina y Uruguay.

- `core/`: cálculo (Kotlin puro). Pruebas: `gradle :core:test`
- `app/`: teléfono (GPS, voz) y pantalla de Android Auto (categoría POI).
- APK: lo genera el workflow `Build Radar APK` de GitHub Actions.

## Datos
`app/src/main/assets/radares_ar.csv`: radares **fijos** autorizados en rutas nacionales, copiados el
2027-01-01 de la [ANSV](https://www.argentina.gob.ar/seguridadvial/radares-autorizados) (CC BY 4.0).
Se excluyeron 5 equipos con coordenadas claramente erróneas (Vicente López serie 155-158, Avia Terai 189).
No se revisaron todos los demás puntos.

`app/src/main/assets/radares_caba.csv`: cinemómetros de la Ciudad de Buenos Aires, de
[BA Data](https://data.buenosaires.gob.ar/dataset/camaras-fijas-control-vehicular) (CC BY 2.5 AR), 2027-01-01.
En ciudad se avisa a menos de 600 m y solo si la cámara está a menos de 50 m de la trayectoria.

`app/src/main/assets/radares_uy.csv`: radares de rutas nacionales de Uruguay, lista de
[ubicaciones del MTOP](https://www.gub.uy/ministerio-transporte-obras-publicas/comunicacion/publicaciones/ubicacion-radares-0),
2027-01-01. Las coordenadas se calcularon interpolando entre los mojones de la capa
`rutas_SD` de geoservicios.mtop.gub.uy (siguiendo el trazado cuando faltan mojones). Quedan sin ubicar:
Young (dos), Chuy, Río Branco, Melo, Campana y Ruta 93 km 2,5. Los equipos pueden operar de forma alternada.

## Limitaciones
- No incluye radares móviles, provinciales ni urbanos fuera de CABA. No trae velocidad máxima.
- La distancia es en línea recta.
- El sentido (ascendente/descendente) se estima; si no se puede, avisa igual.
- En un auto real, Android Auto solo muestra la app si se instala desde Google Play
  (sirve una prueba interna). El APK instalado a mano funciona en el teléfono.
