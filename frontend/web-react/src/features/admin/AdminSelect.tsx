import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { Check, ChevronDown } from 'lucide-react'
import './AdminSelect.css'

export interface AdminSelectOption {
  value: string
  label: string
  disabled?: boolean
}

export interface AdminSelectProps {
  id?: string
  label?: string
  ariaLabel?: string
  value: string
  options: AdminSelectOption[]
  onChange: (value: string) => void
  disabled?: boolean
  placeholder?: string
  className?: string
}

/** Selector desplegable accesible con la identidad visual y modo oscuro de Rupi. */
export function AdminSelect({
  id,
  label,
  ariaLabel,
  value,
  options,
  onChange,
  disabled = false,
  placeholder = 'Selecciona una opción',
  className = '',
}: AdminSelectProps) {
  const autoId = useId()
  const triggerId = id ?? `${autoId}-trigger`
  const labelId = `${autoId}-label`
  const listboxId = `${autoId}-listbox`

  const rootRef = useRef<HTMLDivElement>(null)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const listRef = useRef<HTMLUListElement>(null)

  const [open, setOpen] = useState(false)
  const [openUpward, setOpenUpward] = useState(false)
  const [highlightedIndex, setHighlightedIndex] = useState(-1)

  const selectedOption = options.find(opt => opt.value === value)
  const isPlaceholder = !selectedOption || (selectedOption.disabled && selectedOption.value === '')
  const displayLabel = selectedOption?.label ?? placeholder

  const enabledIndices = options
    .map((opt, idx) => (opt.disabled ? -1 : idx))
    .filter(idx => idx !== -1)

  function computeInitialHighlight(): number {
    const currentIdx = options.findIndex(opt => opt.value === value && !opt.disabled)
    if (currentIdx !== -1) return currentIdx
    return enabledIndices[0] ?? -1
  }

  function openMenu(initialIdx?: number) {
    if (disabled || options.length === 0) return
    if (triggerRef.current) {
      const rect = triggerRef.current.getBoundingClientRect()
      const spaceBelow = window.innerHeight - rect.bottom
      const spaceAbove = rect.top
      setOpenUpward(spaceBelow < 220 && spaceAbove > spaceBelow)
    }
    setHighlightedIndex(initialIdx ?? computeInitialHighlight())
    setOpen(true)
  }

  function closeMenu(returnFocus = false) {
    setOpen(false)
    if (returnFocus) triggerRef.current?.focus()
  }

  function commitOption(opt: AdminSelectOption) {
    if (opt.disabled) return
    onChange(opt.value)
    closeMenu(true)
  }

  useEffect(() => {
    if (!open) return
    function handleOutside(event: MouseEvent) {
      if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
        setOpen(false)
      }
    }
    function handleWindowScroll(event: Event) {
      if (listRef.current && event.target instanceof Node && listRef.current.contains(event.target)) return
      if (triggerRef.current) {
        const rect = triggerRef.current.getBoundingClientRect()
        const spaceBelow = window.innerHeight - rect.bottom
        const spaceAbove = rect.top
        setOpenUpward(spaceBelow < 220 && spaceAbove > spaceBelow)
      }
    }
    document.addEventListener('mousedown', handleOutside)
    window.addEventListener('scroll', handleWindowScroll, true)
    return () => {
      document.removeEventListener('mousedown', handleOutside)
      window.removeEventListener('scroll', handleWindowScroll, true)
    }
  }, [open])

  useEffect(() => {
    if (!open || highlightedIndex < 0) return
    const item = listRef.current?.children.item(highlightedIndex) as HTMLElement | null
    item?.scrollIntoView({ block: 'nearest' })
  }, [open, highlightedIndex])

  function moveHighlight(step: 1 | -1) {
    if (enabledIndices.length === 0) return
    const pos = enabledIndices.indexOf(highlightedIndex)
    if (pos === -1) {
      setHighlightedIndex(enabledIndices[0])
      return
    }
    const nextPos = (pos + step + enabledIndices.length) % enabledIndices.length
    setHighlightedIndex(enabledIndices[nextPos])
  }

  function handleKeyDown(event: KeyboardEvent<HTMLButtonElement>) {
    if (disabled) return
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault()
        if (!open) openMenu(enabledIndices[0] ?? -1)
        else moveHighlight(1)
        break
      case 'ArrowUp':
        event.preventDefault()
        if (!open) openMenu(enabledIndices[enabledIndices.length - 1] ?? -1)
        else moveHighlight(-1)
        break
      case 'Home':
        if (open && enabledIndices.length > 0) {
          event.preventDefault()
          setHighlightedIndex(enabledIndices[0])
        }
        break
      case 'End':
        if (open && enabledIndices.length > 0) {
          event.preventDefault()
          setHighlightedIndex(enabledIndices[enabledIndices.length - 1])
        }
        break
      case 'Enter':
      case ' ':
        event.preventDefault()
        if (!open) {
          openMenu()
        } else if (highlightedIndex >= 0 && options[highlightedIndex] && !options[highlightedIndex].disabled) {
          commitOption(options[highlightedIndex])
        } else {
          closeMenu(true)
        }
        break
      case 'Escape':
        if (open) {
          event.preventDefault()
          closeMenu(true)
        }
        break
      case 'Tab':
        if (open) setOpen(false)
        break
    }
  }

  const selectControl = (
    <div ref={rootRef} className={`rupi-select${open ? ' is-open' : ''}${disabled ? ' is-disabled' : ''}${label ? '' : ` ${className}`.trimEnd()}`}>
      <button
        ref={triggerRef}
        id={triggerId}
        type="button"
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? listboxId : undefined}
        aria-activedescendant={open && highlightedIndex >= 0 ? `${listboxId}-opt-${highlightedIndex}` : undefined}
        aria-labelledby={label ? labelId : undefined}
        aria-label={label ? undefined : ariaLabel}
        disabled={disabled}
        className={`rupi-select-trigger${isPlaceholder ? ' is-placeholder' : ''}`}
        onClick={() => (open ? closeMenu(false) : openMenu())}
        onKeyDown={handleKeyDown}
      >
        <span className="rupi-select-value">{displayLabel}</span>
        <ChevronDown size={18} className="rupi-select-chevron" aria-hidden="true" />
      </button>

      {open && (
        <ul
          ref={listRef}
          id={listboxId}
          role="listbox"
          aria-labelledby={label ? labelId : undefined}
          aria-label={label ? undefined : ariaLabel}
          className={`rupi-select-menu${openUpward ? ' is-upward' : ''}`}
        >
          {options.map((opt, index) => {
            const isSelected = opt.value === value
            const isHighlighted = index === highlightedIndex
            return (
              <li
                key={`${opt.value}-${index}`}
                id={`${listboxId}-opt-${index}`}
                role="option"
                aria-selected={isSelected}
                aria-disabled={opt.disabled || undefined}
                className={`rupi-select-option${isSelected ? ' is-selected' : ''}${isHighlighted ? ' is-highlighted' : ''}${opt.disabled ? ' is-disabled' : ''}`}
                onMouseEnter={() => { if (!opt.disabled) setHighlightedIndex(index) }}
                onMouseDown={event => {
                  event.preventDefault()
                  commitOption(opt)
                }}
              >
                <span className="rupi-select-option-label">{opt.label}</span>
                {isSelected && <Check size={16} className="rupi-select-check" aria-hidden="true" />}
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )

  if (!label) return selectControl

  return (
    <div className={`admin-field rupi-field ${className}`.trim()}>
      <label id={labelId} htmlFor={triggerId}>{label}</label>
      {selectControl}
    </div>
  )
}
