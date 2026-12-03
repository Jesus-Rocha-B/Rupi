import { useState, type ChangeEvent } from 'react'
import { Upload } from 'lucide-react'
import { uploadTeacherMaterial } from '../../services/teacherApi'
import './RouteCoverPicker.css'

const coverNames = [
  'ruta_comunidad', 'ruta_numeros', 'ruta_lectura', 'ruta_bio', 'ruta_religion',
  'ruta_taller', 'ruta_arte', 'ruta_ecosistemas', 'ruta_plaza', 'ruta_mitos',
  'ruta_wari', 'ruta_vocales', 'ruta_fracciones', 'ruta_sentidos', 'ruta_agua',
  'ruta_musica', 'ruta_energia', 'ruta_nutricion', 'ruta_renovables', 'ruta_decimales',
  'ruta_cronicas', 'ruta_argumentos', 'ruta_algebra', 'ruta_oral', 'camino_valle',
]

interface Props {
  value: string
  onChange: (url: string) => void
  disabled?: boolean
}

export function RouteCoverPicker({ value, onChange, disabled = false }: Props) {
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState('')

  async function handleUpload(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      setError('Elige una imagen JPG, PNG o WebP.')
      return
    }
    if (file.size > 15 * 1024 * 1024) {
      setError('La imagen no puede superar 15 MB.')
      return
    }
    setUploading(true)
    setError('')
    try {
      const material = await uploadTeacherMaterial(file)
      onChange(material.downloadUrl)
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'No se pudo subir la portada.')
    } finally {
      setUploading(false)
    }
  }

  return (
    <div className="route-cover-picker">
      <div className="route-cover-picker-heading">
        <div>
          <strong>Portada del roadmap</strong>
          <span>Elige la imagen que verán tus estudiantes.</span>
        </div>
        <label className="route-cover-upload">
          <Upload size={15} aria-hidden="true" />
          {uploading ? 'Subiendo…' : 'Subir imagen'}
          <input type="file" accept="image/jpeg,image/png,image/webp" onChange={handleUpload} disabled={disabled || uploading} />
        </label>
      </div>
      {error && <p className="route-cover-error" role="alert">{error}</p>}
      <div className="route-cover-options" role="group" aria-label="Portadas disponibles">
        {value.startsWith('/api/v1/materials/') && (
          <button type="button" className="route-cover-option is-selected" aria-pressed="true" disabled={disabled || uploading}>
            <img src={value} alt="Portada subida por ti" />
          </button>
        )}
        {coverNames.map((name) => {
          const url = `/images/rutas/${name}.webp`
          return (
            <button key={name} type="button" className={`route-cover-option ${value === url ? 'is-selected' : ''}`}
              aria-label={`Elegir portada ${name.replaceAll('_', ' ')}`} aria-pressed={value === url}
              onClick={() => onChange(url)} disabled={disabled || uploading}>
              <img src={url} alt="" loading="lazy" />
            </button>
          )
        })}
      </div>
    </div>
  )
}
