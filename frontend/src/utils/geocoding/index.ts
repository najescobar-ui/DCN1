/** Búsqueda de direcciones: Mapbox si hay token; si no (o si falla), Photon / OpenStreetMap. */
import { config } from '../../config'
import * as mapbox from './mapbox'
import * as photon from './photon'

export const normalizar = (s: string) =>
  s.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().replace(/\s+/g, ' ').trim()

export interface Lugar {
  etiqueta: string
  lat: number
  lon: number
  /** Número de casa que conoce el mapa para este resultado, si hay. */
  numero?: string
  comuna?: string
  calle?: string
  /** house = dirección exacta, street = calle sin número, place = local o punto de interés. */
  tipo?: 'house' | 'street' | 'place'
}

/** Número escrito por el usuario ("Av. Providencia 1234, Providencia" -> "1234"). */
export function numeroEscrito(texto: string): string | undefined {
  return texto.split(',')[0].match(/\d{1,6}[a-zA-Z]?\b/)?.[0]
}

/** Texto escrito sin el número: "San Jorge 60, Ñuñoa" -> "San Jorge, Ñuñoa". */
export function sinNumero(texto: string): string {
  const numero = numeroEscrito(texto)
  return numero ? texto.replace(numero, '').replace(/\s+,/g, ',').replace(/\s{2,}/g, ' ').trim() : texto
}

/**
 * Ordena por número exacto, comuna y calle escritas; calles y casas antes que locales.
 * Los resultados de otra comuna bajan.
 */
export function ordenar(lugares: Lugar[], escrito: string): Lugar[] {
  const numero = numeroEscrito(escrito)?.toLowerCase()
  const texto = normalizar(escrito)
  // La comuna escrita es lo que sigue al número o a la primera coma.
  const despues = numero ? texto.slice(texto.indexOf(numero) + numero.length) : texto.split(',').slice(1).join(',')
  const comunas = new Set(lugares.map((l) => l.comuna).filter(Boolean).map((c) => normalizar(c!)))
  const comunaEscrita = [...comunas].find((c) => despues.includes(c))
  const calleEscrita = normalizar(sinNumero(texto.split(',')[0]).replace(comunaEscrita ?? '\u0000', ''))
  const puntaje = (l: Lugar) => {
    const mismaCalle = !!l.calle && !!calleEscrita && normalizar(l.calle).includes(calleEscrita)
    let p = 0
    // El número solo cuenta en la calle escrita ("Jorge Monckeberg 60" no es "San Jorge 60").
    if (numero && mismaCalle && l.numero?.toLowerCase() === numero) p += 4
    if (comunaEscrita && l.comuna) p += normalizar(l.comuna) === comunaEscrita ? 3 : -3
    if (mismaCalle) p += 2
    if (l.tipo !== 'place') p += 1
    return p
  }
  return lugares
    .map((l, i) => ({ l, i, p: puntaje(l) }))
    .sort((a, b) => b.p - a.p || a.i - b.i)
    .map((x) => x.l)
}

export const proveedor = config.mapboxToken ? 'mapbox' : 'photon'

const unicos = (lugares: Lugar[]) =>
  lugares.filter((l, i, all) => all.findIndex((o) => o.etiqueta === l.etiqueta || (o.lat === l.lat && o.lon === l.lon)) === i)

/** Photon: el texto completo encuentra casas exactas; sin número, la calle si OSM no tiene la casa. */
async function buscarEnPhoton(texto: string, signal?: AbortSignal): Promise<Lugar[]> {
  const consultas = [texto]
  if (numeroEscrito(texto)) consultas.push(sinNumero(texto))
  return (await Promise.all(consultas.map((q) => photon.buscar(q, signal)))).flat()
}

export async function buscarDirecciones(texto: string, signal?: AbortSignal): Promise<Lugar[]> {
  let resultados: Lugar[] = []
  if (config.mapboxToken) {
    resultados = await mapbox.buscar(texto, config.mapboxToken, signal).catch((error: unknown) => {
      if ((error as Error).name === 'AbortError') throw error
      return [] // cuota, red o token: se usa Photon
    })
  }
  if (resultados.length === 0) {
    resultados = await buscarEnPhoton(texto, signal)
  }
  return ordenar(unicos(resultados), texto).slice(0, 6)
}

export async function direccionEn(lat: number, lon: number): Promise<Lugar | null> {
  if (config.mapboxToken) {
    const lugar = await mapbox.reverso(lat, lon, config.mapboxToken).catch(() => null)
    if (lugar) return lugar
  }
  return photon.reverso(lat, lon)
}

/**
 * Manda lo escrito: OSM tiene pocos números en Chile, así que si el resultado no trae el número
 * se mantienen calle y número escritos, con la comuna y coordenadas del resultado.
 */
export function combinarDireccion(escrito: string, lugar: Lugar): { direccion: string; exacta: boolean } {
  const numero = numeroEscrito(escrito)
  if (!numero || lugar.numero?.toLowerCase() === numero.toLowerCase()) {
    return { direccion: lugar.etiqueta, exacta: true }
  }
  const calle = escrito.split(',')[0].trim()
  // Solo el texto después del número cuenta como comuna ("Providencia 1234" es una calle de Providencia).
  const despuesDelNumero = normalizar(calle.slice(calle.indexOf(numero) + numero.length))
  const comuna = lugar.comuna && !despuesDelNumero.includes(normalizar(lugar.comuna)) ? lugar.comuna : undefined
  return { direccion: comuna ? `${calle}, ${comuna}` : calle, exacta: false }
}
