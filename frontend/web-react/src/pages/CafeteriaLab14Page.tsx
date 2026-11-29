import axios from 'axios'
import { useEffect, useState } from 'react'
import './Semana14.css'

// Práctica local independiente; nunca cobra ni utiliza la base de Rupi.
const api = axios.create({ baseURL: 'http://127.0.0.1:8014/api/', timeout: 10000 })
type Product = { id: number; nombre: string; precio: string; stock: number }
export function CafeteriaLab14Page() {
  const [products, setProducts] = useState<Product[]>([])
  const [cart, setCart] = useState<Record<number, number>>({})
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [query, setQuery] = useState('')
  const [client, setClient] = useState('1')
  const [order, setOrder] = useState<{ id: number; total: string; estado: string } | null>(null)
  const [refresh, setRefresh] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    const timer = setTimeout(() => {
      setLoading(true)
      api.get<Product[]>('productos/', { params: { search: query }, signal: controller.signal })
        .then(r => { if (!controller.signal.aborted) { setProducts(r.data); setError('') } })
        .catch(() => { if (!controller.signal.aborted) setError('No se pudo cargar. Inicia la práctica en el puerto 8014.') })
        .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    }, 200)
    return () => { clearTimeout(timer); controller.abort() }
  }, [query, refresh])
  async function purchase() {
    setBusy(true); setError('')
    try {
      const r = await api.post('pedidos/', { cliente: Number(client), lineas: Object.entries(cart).map(([producto, cantidad]) => ({ producto: Number(producto), cantidad })) })
      setOrder(r.data); setCart({}); setRefresh(n => n + 1)
    } catch (e) { setError(axios.isAxiosError(e) ? JSON.stringify(e.response?.data || 'Sin conexión') : 'No se pudo registrar.') }
    finally { setBusy(false) }
  }
  async function pay() {
    if (!order) return
    setBusy(true); setError('')
    try { const r = await api.post(`pedidos/${order.id}/pago-simulado/`); setOrder({ ...order, estado: r.data.estado }) }
    catch { setError('No se pudo simular el pago.') } finally { setBusy(false) }
  }
  const quantity = Object.values(cart).reduce((a, b) => a + b, 0)
  return <main className="s14-practice"><section className="s14-panel"><h1>Cafetería de práctica</h1><p>Laboratorio 14. Datos de ejemplo y pago simulado, sin dinero real.</p>
    {error && <p role="alert" className="s14-error">{error}</p>}
    <label>Buscar producto<input value={query} onChange={e => setQuery(e.target.value)} /></label>
    {loading ? <p role="status">Cargando productos…</p> : <ul className="s14-list">{products.map(p => <li key={p.id}><div><strong>{p.nombre}</strong><p>S/ {Number(p.precio).toFixed(2)} · Stock: {p.stock}</p></div><button disabled={busy || (cart[p.id] || 0) >= p.stock} onClick={() => setCart(c => ({ ...c, [p.id]: (c[p.id] || 0) + 1 }))}>Agregar</button></li>)}</ul>}
    {!loading && !products.length && <p>No hay productos para esta búsqueda.</p>}
    <h2>Carrito de práctica</h2><p>{quantity} unidades seleccionadas. Django calculará el total con los precios reales de la base.</p>
    <div className="s14-actions"><label>ID del cliente de práctica<input type="number" min={1} required value={client} onChange={e => setClient(e.target.value)} /></label><button disabled={busy || !quantity || Number(client) < 1} onClick={() => void purchase()}>Registrar pedido</button><button disabled={busy} onClick={() => setCart({})}>Vaciar carrito</button></div>
    {order && <section><h2>Pedido {order.id}</h2><p>Total calculado por Django: S/ {order.total} · {order.estado}</p><button disabled={busy || order.estado !== 'PENDIENTE'} onClick={() => void pay()}>Simular pago sin cobro</button></section>}
  </section></main>
}
