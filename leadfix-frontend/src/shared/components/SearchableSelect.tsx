import { useEffect, useId, useRef, useState } from "react";
import { useLanguage } from "../i18n/LanguageContext";

type SearchableSelectProps<T> = {
  label: string;
  helperText?: string;
  placeholder?: string;
  selectedItem: T | null;
  getKey: (item: T) => number | string;
  renderItem: (item: T) => string;
  loadOptions: (query: string) => Promise<T[]>;
  onSelect: (item: T) => void;
  onClear: () => void;
  disabled?: boolean;
};

export function SearchableSelect<T>({
  label,
  helperText,
  placeholder = "Start typing to search",
  selectedItem,
  getKey,
  renderItem,
  loadOptions,
  onSelect,
  onClear,
  disabled = false
}: SearchableSelectProps<T>) {
  const { t } = useLanguage();
  const inputId = useId();
  const rootRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [query, setQuery] = useState("");
  const [options, setOptions] = useState<T[]>([]);
  const [isOpen, setIsOpen] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!isOpen || disabled) {
      return;
    }

    const timeoutId = window.setTimeout(async () => {
      setIsLoading(true);
      setError(null);

      try {
        setOptions(await loadOptions(query.trim()));
      } catch (loadError) {
        setOptions([]);
        setError(loadError instanceof Error ? loadError.message : t("activities.noMatches"));
      } finally {
        setIsLoading(false);
      }
    }, 300);

    return () => window.clearTimeout(timeoutId);
  }, [isOpen, query, loadOptions, disabled, t]);

  useEffect(() => {
    if (disabled) {
      setIsOpen(false);
      setOptions([]);
      setQuery("");
    }
  }, [disabled]);

  useEffect(() => {
    if (isOpen && !disabled) {
      inputRef.current?.focus();
    }
  }, [isOpen, disabled]);

  useEffect(() => {
    function handlePointerDown(event: PointerEvent) {
      if (!rootRef.current?.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setIsOpen(false);
      }
    }

    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);

    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, []);

  function handleSelect(item: T) {
    onSelect(item);
    setQuery("");
    setIsOpen(false);
  }

  function handleClear() {
    onClear();
    setQuery("");
    setIsOpen(false);
    setOptions([]);
    setError(null);
  }

  const showInput = !selectedItem || isOpen;

  return (
    <div className="searchableSelect" ref={rootRef}>
      <label htmlFor={showInput ? inputId : undefined}>{label}</label>
      <div className="searchableSelectControl">
        <div className={`searchableSelectField ${selectedItem && !isOpen ? "searchableSelectField--selected" : ""} ${disabled ? "searchableSelectField--disabled" : ""}`}>
          {showInput ? (
            <input
              id={inputId}
              ref={inputRef}
              value={query}
              disabled={disabled}
              onFocus={() => {
                if (!disabled) {
                  setIsOpen(true);
                }
              }}
              onChange={(event) => {
                setQuery(event.target.value);
                setIsOpen(!disabled);
              }}
              onKeyDown={(event) => {
                if (event.key === "Escape") {
                  setIsOpen(false);
                  (event.target as HTMLInputElement).blur();
                }
              }}
              placeholder={selectedItem ? placeholder : placeholder}
              autoComplete="off"
            />
          ) : selectedItem ? (
            <button
              id={inputId}
              type="button"
              className="searchableSelectValue"
              disabled={disabled}
              onClick={() => {
                if (!disabled) {
                  setIsOpen(true);
                }
              }}
              aria-label={`Selected ${label}: ${renderItem(selectedItem)}. Click to replace.`}
            >
              <span>{renderItem(selectedItem)}</span>
            </button>
          ) : null}
          {selectedItem ? (
            <button
              type="button"
              className="searchableSelectClear"
              onClick={handleClear}
              disabled={disabled}
              aria-label={`Clear ${label}`}
            >
              x
            </button>
          ) : null}
        </div>
        {isOpen ? (
          <div className="searchableSelectMenu">
            {isLoading ? <div className="searchableSelectState">{t("activities.searching")}</div> : null}
            {error ? <div className="searchableSelectState">{error}</div> : null}
            {!isLoading && !error && options.length === 0 ? (
              <div className="searchableSelectState">{t("activities.noMatches")}</div>
            ) : null}
            {!isLoading && !error
              ? options.map((item) => (
                  <button key={getKey(item)} type="button" onMouseDown={(event) => event.preventDefault()} onClick={() => handleSelect(item)}>
                    {renderItem(item)}
                  </button>
                ))
              : null}
          </div>
        ) : null}
      </div>
      {helperText ? <span className="helperText">{helperText}</span> : null}
    </div>
  );
}
