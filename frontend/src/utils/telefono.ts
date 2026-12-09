/** Móvil chileno: 9 dígitos que parten con 9, con +56 opcional. */
export function telefonoValido(value: string): boolean {
  return /^(\+?56)?9\d{8}$/.test(value.replace(/[\s-]/g, ''))
}

export function formatearTelefono(value: string): string {
  const d = value.replace(/\D/g, '').replace(/^56/, '')
  return d.length === 9 ? `+56 ${d[0]} ${d.slice(1, 5)} ${d.slice(5)}` : value
}
