import { useEffect, useState, type FormEvent } from 'react'
import { AdminApiError, type Administrator, type MaterialEducativo, type CategoriaMaterial,
  listMaterials, getMaterial, saveMaterial, deleteMaterial, listMaterialCategories, createMaterialCategory } from '../services/adminApi'
import './Semana14.css'

type Props = { admin: Administrator; onSessionLost: (message: string) => void }
export function MaterialesPage({ admin, onSessionLost }: Props) {
  const [items, setItems] = useState<MaterialEducativo[]>([])
  const [categories, setCategories] = useState<CategoriaMaterial[]>([])
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<MaterialEducativo | null>(null)
  const [editing, setEditing] = useState<MaterialEducativo | 'new' | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [refresh, setRefresh] = useState(0)
  const [categoryName, setCategoryName] = useState('')
  const writable = admin.permisos.includes('curriculo.gestionar')
  function fail(e: unknown) {
    if (e instanceof AdminApiError && e.status === 401) onSessionLost(e.message)
    else setError(e instanceof Error ? e.message : 'No se pudo completar la acción.')
  }
  // S14: listado real con búsqueda HTTP; cleanup evita aplicar respuestas antiguas.
  useEffect(() => {
    const controller = new AbortController()
    const timer = setTimeout(() => {
      setLoading(true); setError('')
      Promise.all([listMaterials(query, controller.signal), listMaterialCategories(controller.signal)])
        .then(([rows, cats]) => { if (!controller.signal.aborted) { setItems(rows); setCategories(cats) } })
        .catch(e => { if (!controller.signal.aborted) { if (e instanceof AdminApiError && e.status === 401) onSessionLost(e.message); else setError(e instanceof Error ? e.message : 'No se pudieron cargar los materiales.') } })
        .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    }, 250)
    return () => { clearTimeout(timer); controller.abort() }
  }, [query, refresh, onSessionLost])

  async function detail(id: string) {
    setBusy(true); setError('')
    try { setSelected(await getMaterial(id)); setEditing(null) } catch (e) { fail(e) } finally { setBusy(false) }
  }
  async function remove(item: MaterialEducativo) {
    if (!window.confirm(`¿Eliminar el borrador «${item.titulo}» y sus actividades?`)) return
    setBusy(true); setError('')
    try { await deleteMaterial(item.id); setItems(rows => rows.filter(r => r.id !== item.id)); setSelected(null) }
    catch (e) { fail(e) } finally { setBusy(false) }
  }
  async function category(e: FormEvent) {
    e.preventDefault(); setBusy(true); setError('')
    try { const c = await createMaterialCategory(categoryName.trim()); setCategories(rows => [...rows, c]); setCategoryName('') }
    catch (e) { fail(e) } finally { setBusy(false) }
  }
  return <section className="s14-panel" aria-labelledby="materiales-title">
    <header><h1 id="materiales-title">Materiales educativos</h1><p>Organiza consignas y actividades para preparar las clases.</p></header>
    {error && <p role="alert" className="s14-error">{error}</p>}
    {editing ? <MaterialForm key={editing === 'new' ? 'new' : editing.id} material={editing === 'new' ? null : editing} categories={categories}
      onCancel={() => setEditing(null)} onSaved={row => { setSelected(row); setEditing(null); setRefresh(n => n + 1) }} onError={fail} />
      : selected ? <article className="s14-detail">
        <button className="admin-btn" onClick={() => setSelected(null)}>Volver al listado</button>
        <h2>{selected.titulo}</h2><p>{selected.categoria_nombre} · {selected.estado}</p><p>{selected.descripcion}</p>
        <h3>Actividades</h3><ol>{selected.actividades.map(a => <li key={a.id || a.orden}>{a.consigna}</li>)}</ol>
        {writable && selected.estado === 'BORRADOR' && <div className="s14-actions"><button className="admin-btn" onClick={() => setEditing(selected)}>Editar borrador</button><button className="admin-btn" disabled={busy} onClick={() => void remove(selected)}>Eliminar borrador</button></div>}
        {selected.estado === 'PUBLICADO' && <p>Publicado: conserva su contenido y no admite cambios ni eliminación.</p>}
      </article> : <>
        <div className="s14-actions"><label>Buscar material<input value={query} onChange={e => setQuery(e.target.value)} placeholder="Título, descripción o categoría" /></label>
          {writable && <button className="admin-btn admin-btn--primary" disabled={!categories.length || busy} onClick={() => setEditing('new')}>Nuevo material</button>}</div>
        {loading ? <p role="status">Cargando materiales…</p> : <><p>{items.length} materiales encontrados</p><ul className="s14-list">{items.map(item => <li key={item.id}><div><strong>{item.titulo}</strong><p>{item.categoria_nombre} · {item.estado}</p></div><button className="admin-btn" disabled={busy} onClick={() => void detail(item.id)}>Ver detalle</button></li>)}</ul>{!items.length && <p>No hay materiales para esta búsqueda.</p>}</>}
        {writable && <details><summary>Crear una categoría</summary><form onSubmit={category} className="s14-actions"><label>Nombre de categoría<input required maxLength={100} value={categoryName} onChange={e => setCategoryName(e.target.value)} /></label><button className="admin-btn" disabled={busy || !categoryName.trim()}>Guardar categoría</button></form></details>}
      </>}
  </section>
}

function MaterialForm({ material, categories, onSaved, onCancel, onError }: {
  material: MaterialEducativo | null; categories: CategoriaMaterial[]; onSaved: (m: MaterialEducativo) => void; onCancel: () => void; onError: (e: unknown) => void
}) {
  const [title, setTitle] = useState(material?.titulo || '')
  const [description, setDescription] = useState(material?.descripcion || '')
  const [category, setCategory] = useState(material?.categoria || categories[0]?.id || '')
  const [activities, setActivities] = useState(material?.actividades.map(a => a.consigna).join('\n') || '')
  const [state, setState] = useState<'BORRADOR' | 'PUBLICADO'>('BORRADOR')
  const [busy, setBusy] = useState(false)
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (busy) return
    setBusy(true)
    try {
      const row = await saveMaterial(material?.id || null, { titulo: title, descripcion: description, categoria: category, estado: state,
        actividades: activities.split('\n').map(s => s.trim()).filter(Boolean).map((consigna, i) => ({ orden: i + 1, consigna })) })
      onSaved(row)
    } catch (e) { onError(e) } finally { setBusy(false) }
  }
  return <form onSubmit={submit} className="s14-form"><h2>{material ? 'Editar borrador' : 'Nuevo material'}</h2><fieldset disabled={busy}>
    <label>Título<input required minLength={5} maxLength={180} value={title} onChange={e => setTitle(e.target.value)} /></label>
    <label>Categoría<select required value={category} onChange={e => setCategory(e.target.value)}>{categories.map(c => <option key={c.id} value={c.id}>{c.nombre}</option>)}</select></label>
    <label>Descripción<textarea required minLength={10} value={description} onChange={e => setDescription(e.target.value)} /></label>
    <label>Actividades, una por línea<textarea required value={activities} onChange={e => setActivities(e.target.value)} rows={5} /></label>
    <small>Cada actividad debe tener entre 10 y 1000 caracteres.</small>
    <label>Estado<select value={state} onChange={e => setState(e.target.value as 'BORRADOR' | 'PUBLICADO')}><option value="BORRADOR">Borrador</option><option value="PUBLICADO">Publicado (solo lectura después de guardar)</option></select></label>
    <div className="s14-actions"><button className="admin-btn admin-btn--primary">{busy ? 'Guardando…' : 'Guardar material'}</button><button type="button" className="admin-btn" onClick={onCancel}>Cancelar</button></div>
    </fieldset></form>
}
