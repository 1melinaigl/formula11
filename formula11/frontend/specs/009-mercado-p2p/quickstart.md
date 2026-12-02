# Quickstart: Mercado P2P (frontend)

```bash
cd formula11/frontend
npm install
npm run dev        # con el backend en http://localhost:8080
npm test && npm run lint && npm run build
```

Prueba manual con dos usuarios (A y B) y el backend de la 019:

1. B compra 10 tokens de un jugador desde su detalle.
2. A abre el detalle del mismo jugador → "Ofertas P2P" → "Publicar oferta" → "Quiero comprar", 5 tokens a un precio dentro del rango → "Publicar oferta". El panel se cierra y la oferta aparece en Mis ofertas como Abierta.
3. B entra a "Mercado P2P" desde el menú → pestaña Vender → "Vender" en la oferta de A, 2 tokens → "Confirmar". Ve "Vendiste 2 tokens…".
4. A ve la oferta con 3 pendientes en Mis ofertas y la cancela. Su historial muestra la compra con B como contraparte y "(P2P)".
5. Con el superusuario: el menú no muestra "Mercado P2P" y `/mercado` muestra el aviso.
