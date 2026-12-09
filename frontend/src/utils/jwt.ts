/** Cambia un char al medio de la firma: mismos claims, firma inválida.
 * (No el último: sus bits bajos son padding base64url y pueden decodificar igual.) */
export function alterarFirma(token: string): string {
  const [header, payload, firma = ''] = token.split('.')
  const i = Math.floor(firma.length / 2)
  const nuevo = firma[i] === 'A' ? 'B' : 'A'
  return [header, payload, firma.slice(0, i) + nuevo + firma.slice(i + 1)].join('.')
}
