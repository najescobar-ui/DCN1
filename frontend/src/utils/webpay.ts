/** Webpay Plus espera que el navegador haga POST de token_ws a la URL de la transacción. */
export function irAWebpay(url: string, token: string): void {
  const form = document.createElement('form')
  form.method = 'POST'
  form.action = url
  const input = document.createElement('input')
  input.type = 'hidden'
  input.name = 'token_ws'
  input.value = token
  form.appendChild(input)
  document.body.appendChild(form)
  form.submit()
}
