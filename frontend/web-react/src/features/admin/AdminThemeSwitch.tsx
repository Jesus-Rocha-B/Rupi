interface Props {
  dark: boolean
  onToggle: () => void
  floating?: boolean
}

/** Switch deslizante Luna / Sol con animación de rayos y destello lunar al estilo de la consola Rupi. */
export function AdminThemeSwitch({ dark, onToggle, floating = false }: Props) {
  return (
    <button
      type="button"
      className={`console-theme${floating ? ' console-theme--floating' : ''}`}
      data-switch="true"
      data-active={dark ? '0' : '1'}
      aria-pressed={dark}
      aria-label={dark ? 'Cambiar a tema claro' : 'Cambiar a tema oscuro'}
      title={dark ? 'Cambiar a tema claro' : 'Cambiar a tema oscuro'}
      onClick={onToggle}
    >
      <span className={`console-theme-slot console-theme-slot--moon${dark ? ' is-current' : ''}`} aria-hidden="true">
        <svg className="theme-icon theme-icon-moon" viewBox="0 0 24 24" width="20" height="20" fill="none">
          <path
            className="moon-body"
            d="M20.2 14.4A8.5 8.5 0 0 1 9.6 3.8a8.5 8.5 0 1 0 10.6 10.6Z"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <path
            className="moon-spark moon-spark--main"
            d="M17.5 4.2v3.2M15.9 5.8h3.2"
            stroke="currentColor"
            strokeWidth="1.9"
            strokeLinecap="round"
          />
          <circle className="moon-spark moon-spark--dot" cx="20" cy="9.2" r="1.15" fill="currentColor" />
        </svg>
      </span>
      <span className={`console-theme-slot console-theme-slot--sun${!dark ? ' is-current' : ''}`} aria-hidden="true">
        <svg className="theme-icon theme-icon-sun" viewBox="0 0 24 24" width="20" height="20" fill="none">
          <circle
            className="sun-core"
            cx="12"
            cy="12"
            r="4.2"
            stroke="currentColor"
            strokeWidth="2"
          />
          <g className="sun-rays" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
            <path d="M12 2.2v2.3M12 19.5v2.3M2.2 12h2.3M19.5 12h2.3M5.1 5.1l1.6 1.6M17.3 17.3l1.6 1.6M18.9 5.1l-1.6 1.6M6.7 17.3l-1.6 1.6" />
          </g>
        </svg>
      </span>
    </button>
  )
}
