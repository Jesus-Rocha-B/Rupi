const topics: [string, string][] = [
  ['valle sagrado', 'camino_valle'],
  ['crónicas', 'ruta_cronicas'],
  ['taller de cuentos', 'ruta_taller'],
  ['vocales', 'ruta_vocales'],
  ['argumentativos', 'ruta_argumentos'],
  ['informativos', 'ruta_oral'],
  ['mitos y narraciones', 'ruta_mitos'],
  ['primeros números', 'ruta_numeros'],
  ['fracciones', 'ruta_fracciones'],
  ['decimales', 'ruta_decimales'],
  ['proporcionalidad', 'ruta_algebra'],
  ['ciudadela wari', 'ruta_wari'],
  ['plaza', 'ruta_plaza'],
  ['sentidos', 'ruta_sentidos'],
  ['fuerza del sol', 'ruta_energia'],
  ['ecosistemas', 'ruta_ecosistemas'],
  ['cuerpo humano', 'ruta_nutricion'],
  ['renovables', 'ruta_renovables'],
  ['retablos', 'ruta_arte'],
  ['religiosa', 'ruta_religion'],
  ['música', 'ruta_musica'],
  ['agua', 'ruta_agua'],
  ['comunidad', 'ruta_comunidad'],
  ['lectura', 'ruta_lectura'],
  ['biodiversidad', 'ruta_bio'],
  ['geometría en ayacucho', 'ruta_algebra'],
  ['palomas', 'ruta_plaza'],
  ['campanas', 'ruta_plaza'],
  ['monedas', 'ruta_decimales'],
  ['rimas', 'ruta_vocales'],
  ['retablo', 'ruta_arte'],
  ['cadenas', 'ruta_ecosistemas'],
  ['nutrición', 'ruta_nutricion'],
  ['viento', 'ruta_energia'],
  ['plantas', 'ruta_bio'],
  ['entrevista', 'ruta_cronicas'],
  ['tradición oral', 'ruta_oral'],
  ['ángulos', 'ruta_wari'],
]

const subjects: [string, string][] = [
  ['comunic', 'ruta_lectura'],
  ['matem', 'ruta_numeros'],
  ['ciencia', 'ruta_bio'],
  ['arte', 'ruta_arte'],
  ['relig', 'ruta_religion'],
]

export function routeIllustration(title: string, area: string, routeTitle = '') {
  const match = (text: string, rules: [string, string][]) =>
    rules.find(([keyword]) => text.toLowerCase().includes(keyword))?.[1]
  const image = match(title, topics) ?? match(routeTitle, topics) ?? match(area, subjects) ?? 'ruta_comunidad'
  return `${import.meta.env.BASE_URL}images/rutas/${image}.webp`
}
