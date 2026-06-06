import type { TeamUser } from "../types/user";
import { useLanguage } from "../i18n/LanguageContext";
import { SearchableSelect } from "./SearchableSelect";

type EmployeeMultiSelectProps = {
  label: string;
  helperText?: string;
  placeholder?: string;
  selectedEmployees: TeamUser[];
  loadOptions: (query: string) => Promise<TeamUser[]>;
  loadAllOptions: () => Promise<TeamUser[]>;
  onChange: (employees: TeamUser[]) => void;
  disabled?: boolean;
};

export function EmployeeMultiSelect({
  label,
  helperText,
  placeholder,
  selectedEmployees,
  loadOptions,
  loadAllOptions,
  onChange,
  disabled = false
}: EmployeeMultiSelectProps) {
  const { t } = useLanguage();
  const selectedIds = new Set(selectedEmployees.map((employee) => employee.id));

  async function loadAvailableOptions(query: string) {
    const options = await loadOptions(query);
    return options.filter((employee) => !selectedIds.has(employee.id));
  }

  async function handleSelectAll() {
    onChange(await loadAllOptions());
  }

  function handleSelect(employee: TeamUser) {
    onChange([...selectedEmployees, employee]);
  }

  function handleRemove(employeeId: number) {
    onChange(selectedEmployees.filter((employee) => employee.id !== employeeId));
  }

  return (
    <div className="employeeMultiSelect">
      <SearchableSelect<TeamUser>
        label={label}
        selectedItem={null}
        getKey={(employee) => employee.id}
        renderItem={formatEmployeeOption}
        loadOptions={loadAvailableOptions}
        onSelect={handleSelect}
        onClear={() => undefined}
        placeholder={placeholder}
        helperText={helperText}
        disabled={disabled}
      />

      <div className="employeeMultiSelectActions">
        <button className="ghostButton" type="button" onClick={handleSelectAll} disabled={disabled}>
          {t("common.selectAllEmployees")}
        </button>
        {selectedEmployees.length > 0 ? (
          <button className="ghostButton" type="button" onClick={() => onChange([])} disabled={disabled}>
            {t("common.clear")}
          </button>
        ) : null}
      </div>

      {selectedEmployees.length > 0 ? (
        <div className="employeeChipList" aria-label={t("common.selectedEmployees")}>
          {selectedEmployees.map((employee) => (
            <span className="employeeChip" key={employee.id}>
              <span>{formatEmployeeOption(employee)}</span>
              <button type="button" onClick={() => handleRemove(employee.id)} disabled={disabled} aria-label={`Remove ${employee.fullName}`}>
                x
              </button>
            </span>
          ))}
        </div>
      ) : null}
    </div>
  );
}

function formatEmployeeOption(employee: TeamUser) {
  return [employee.fullName, employee.role, employee.email].filter(Boolean).join(" · ");
}
