import { test } from 'node:test'
import assert from 'node:assert/strict'
import { eventDatesLabel, eventStatusText } from '../src/features/events/eventText.ts'
import type { EventSummary } from '../src/services/eventsApi.ts'

const base: EventSummary = {
  codigo: 'reto-de-los-incas',
  titulo: 'El reto de los incas',
  descripcion: '',
  metaAciertos: 8,
  totalPreguntas: 10,
  iniciaEn: '2026-12-01T05:00:00Z',
  terminaEn: '2027-02-01T04:59:59.999999Z',
  estado: 'ACTIVO',
  progreso: { videoVisto: false, mejorPuntaje: null, intentos: 0, completado: false, completadoEn: null },
  premio: { codigo: 'RUPI_INCA', nombre: 'Rupi Inca', ganado: false, equipado: false },
}

test('las fechas se muestran en hora de Perú', () => {
  assert.equal(eventDatesLabel(base), 'Hasta el 31 de enero')
  assert.equal(eventDatesLabel({ ...base, estado: 'PROXIMO' }), 'Empieza el 1 de diciembre')
  assert.equal(eventDatesLabel({ ...base, estado: 'TERMINADO' }), 'Terminó el 31 de enero')
  assert.equal(eventDatesLabel({ ...base, terminaEn: null }), 'Disponible todo el año')
})

test('el estado de la tarjeta sigue el avance de la cuenta', () => {
  assert.equal(eventStatusText(base), 'Consigue 8 de 10 aciertos')
  const tried = { ...base, progreso: { ...base.progreso, mejorPuntaje: 6, intentos: 1 } }
  assert.equal(eventStatusText(tried), 'Mejor intento: 6 de 10 · Meta: 8')
  const won = { ...base, progreso: { ...base.progreso, mejorPuntaje: 9, completado: true } }
  assert.equal(eventStatusText(won), 'Mejor intento: 9 de 10 · Premio ganado')
})
