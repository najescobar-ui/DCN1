/** Datos de contacto y pago de la empresa (ficticios, solo demo). */
export const EMPRESA = {
  nombre: 'Pedidos360 SpA',
  rut: '76.360.360-0',
  email: 'pagos@pedidos360.cl',
  banco: 'Banco de Chile',
  tipoCuenta: 'Cuenta Corriente',
  numeroCuenta: '00-360-36036-00',
  /** WhatsApp en formato internacional sin "+". Vacío: el usuario elige el destinatario. */
  whatsapp: '',
  redes: {
    instagram: 'https://www.instagram.com/',
    facebook: 'https://www.facebook.com/',
  },
}

export const whatsappLink = (mensaje: string) =>
  `https://wa.me/${EMPRESA.whatsapp}?text=${encodeURIComponent(mensaje)}`

/** Tarjeta de prueba de Transbank (integración) para pagar en la demo. */
export const TARJETA_PRUEBA = {
  numero: '4051 8856 0044 6623',
  cvv: '123',
  vencimiento: 'cualquier fecha futura',
  rut: '11.111.111-1',
  clave: '123',
}
