import { FormEvent, useEffect, useState } from "react";
import { ApiError } from "../../shared/api/client";
import { usersApi } from "../../shared/api/users";
import { EmptyState } from "../../shared/components/EmptyState";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayDate, getRoleLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import type { UserRole } from "../../shared/types/auth";
import type { TeamUser, UserCreateRequest, UserUpdateRequest } from "../../shared/types/user";

type FormMode = "create" | "edit";

type UserFormState = {
  fullName: string;
  email: string;
  telegramUsername: string;
  password: string;
  role: Exclude<UserRole, "OWNER">;
};

const emptyForm: UserFormState = {
  fullName: "",
  email: "",
  telegramUsername: "",
  password: "",
  role: "TECHNICIAN"
};

const editableRoles: Array<Exclude<UserRole, "OWNER">> = ["MANAGER", "TECHNICIAN"];

export function UsersPage() {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const isOwner = user?.role === "OWNER";
  const canViewTeam = user?.role === "OWNER" || user?.role === "MANAGER";
  const [users, setUsers] = useState<TeamUser[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [updatingId, setUpdatingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [formMode, setFormMode] = useState<FormMode>("create");
  const [editingUser, setEditingUser] = useState<TeamUser | null>(null);
  const [form, setForm] = useState<UserFormState>(emptyForm);

  async function loadUsers() {
    setIsLoading(true);
    setError(null);
    try {
      setUsers(await usersApi.list());
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
    }
  }

  useEffect(() => {
    if (canViewTeam) {
      loadUsers();
      return;
    }
    setIsLoading(false);
  }, [canViewTeam]);

  function openCreateForm() {
    setFormMode("create");
    setEditingUser(null);
    setForm(emptyForm);
    setFormError(null);
    setIsFormOpen(true);
  }

  function openEditForm(teamUser: TeamUser) {
    setFormMode("edit");
    setEditingUser(teamUser);
    setForm({
      fullName: teamUser.fullName,
      email: teamUser.email,
      telegramUsername: teamUser.telegramUsername ?? "",
      password: "",
      role: teamUser.role === "OWNER" ? "MANAGER" : teamUser.role
    });
    setFormError(null);
    setIsFormOpen(true);
  }

  function closeForm() {
    if (isSaving) return;
    setIsFormOpen(false);
    setEditingUser(null);
    setForm(emptyForm);
    setFormError(null);
  }

  async function handleFormSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);
    const validationError = validateForm(form, formMode, t);
    if (validationError) { setFormError(validationError); return; }
    setIsSaving(true);
    try {
      if (formMode === "edit" && editingUser) {
        const request: UserUpdateRequest = {
          fullName: form.fullName,
          email: form.email,
          telegramUsername: form.telegramUsername
        };
        await usersApi.update(editingUser.id, request);
      } else {
        const request: UserCreateRequest = {
          fullName: form.fullName,
          email: form.email,
          password: form.password,
          role: form.role,
          telegramUsername: form.telegramUsername
        };
        await usersApi.create(request);
      }
      closeForm();
      await loadUsers();
    } catch (saveError) {
      setFormError(toErrorMessage(saveError));
    } finally {
      setIsSaving(false);
    }
  }

  async function handleRoleChange(teamUser: TeamUser, role: Exclude<UserRole, "OWNER">) {
    if (teamUser.role === role) return;
    setUpdatingId(teamUser.id);
    setError(null);
    try {
      await usersApi.updateRole(teamUser.id, role);
      await loadUsers();
    } catch (updateError) {
      setError(toErrorMessage(updateError));
    } finally {
      setUpdatingId(null);
    }
  }

  async function handleEnabledChange(teamUser: TeamUser, enabled: boolean) {
    setUpdatingId(teamUser.id);
    setError(null);
    try {
      await usersApi.updateEnabled(teamUser.id, enabled);
      await loadUsers();
    } catch (updateError) {
      setError(toErrorMessage(updateError));
    } finally {
      setUpdatingId(null);
    }
  }

  async function handleGenerateTelegramInvite(teamUser: TeamUser, regenerate = false) {
    setUpdatingId(teamUser.id);
    setError(null);
    setNotice(null);
    try {
      const invite = regenerate
        ? await usersApi.regenerateTelegramInvite(teamUser.id)
        : await usersApi.generateTelegramInvite(teamUser.id);
      await copyText(invite.inviteLink);
      setNotice(t("team.telegramInviteCopied"));
      await loadUsers();
    } catch (inviteError) {
      setError(toErrorMessage(inviteError));
    } finally {
      setUpdatingId(null);
    }
  }

  async function handleCopyTelegramInvite(teamUser: TeamUser) {
    if (!teamUser.telegramInviteLink) return;
    setNotice(null);
    try {
      await copyText(teamUser.telegramInviteLink);
      setNotice(t("team.telegramInviteCopied"));
    } catch {
      setError(t("team.telegramInviteCopyFailed"));
    }
  }

  if (!canViewTeam) {
    return (
      <section className="pageStack">
        <div className="pageHeader">
          <div>
            <p className="eyebrow">{t("team.eyebrow")}</p>
            <h2>{t("team.title")}</h2>
          </div>
        </div>
        <div className="dashboardError" role="alert">
          <div>
            <h3>{t("team.restrictedTitle")}</h3>
            <p>{t("team.restrictedDesc")}</p>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section className="pageStack">
      {/* ── Header ── */}
      <div className="pageHeader">
        <div>
          <p className="eyebrow">{t("team.eyebrow")}</p>
          <h2>{t("team.title")}</h2>
          <p className="teamSubtitle">{t("team.subtitle")}</p>
        </div>
        {isOwner ? (
          <button className="primaryButton" type="button" onClick={openCreateForm}>
            {t("team.addMember")}
          </button>
        ) : null}
      </div>

      {/* ── Team list panel ── */}
      <section className="tablePanel">
        <div className="panelHeaderRow">
          <div>
            <h3>{t("team.companyUsers")}</h3>
            <p>{isOwner ? t("team.ownerPanel") : t("team.managerPanel")}</p>
          </div>
        </div>

        {error ? (
          <div className="dashboardError tableError" role="alert">
            <div>
              <h3>{t("team.loadError")}</h3>
              <p>{error}</p>
            </div>
            <button className="secondaryButton" type="button" onClick={loadUsers}>
              {t("common.tryAgain")}
            </button>
          </div>
        ) : null}

        {notice ? <p className="inlineNotice">{notice}</p> : null}

        {isLoading ? (
          <div className="dashboardLoading">
            <Spinner label={t("team.loading")} />
          </div>
        ) : users.length === 0 ? (
          <EmptyState title={t("team.emptyTitle")} description={t("team.emptyDescription")} />
        ) : (
          <div className="teamMemberList">
            {users.map((teamUser) => {
              const isSelf = teamUser.id === user?.id;
              return (
                <article
                  key={teamUser.id}
                  className={`teamEmployeeCard${!teamUser.enabled ? " teamEmployeeCard--disabled" : ""}`}
                >
                  <div className="teamEmployeeTop">
                    <div className="teamEmployeeIdentity">
                      <div className="teamMemberAvatar" aria-hidden="true">
                        {getInitials(teamUser.fullName)}
                      </div>
                      <div className="teamMemberContent">
                        <div className="teamMemberNameRow">
                          <span className="teamMemberName">{teamUser.fullName}</span>
                          {isSelf ? <span className="teamMemberSelfBadge">{t("team.thisIsYourAccount")}</span> : null}
                        </div>
                        <p className="teamMemberEmail">{teamUser.email}</p>
                        <p className="teamMemberMeta">
                          {t("team.created")} · {formatDisplayDate(teamUser.createdAt, language, { dateStyle: "medium" })}
                        </p>
                      </div>
                    </div>

                    <div className="teamEmployeeControls">
                      <div className="teamMemberBadges" aria-label={t("team.status")}>
                        {isOwner && teamUser.role !== "OWNER" ? (
                          <select
                            className="inlineSelect teamRoleSelect"
                            value={teamUser.role}
                            disabled={updatingId === teamUser.id}
                            onChange={(event) => handleRoleChange(teamUser, event.target.value as Exclude<UserRole, "OWNER">)}
                            aria-label={`Change role for ${teamUser.fullName}`}
                          >
                            {editableRoles.map((role) => (
                              <option key={role} value={role}>{getRoleLabel(role, language)}</option>
                            ))}
                          </select>
                        ) : (
                          <span className={`roleBadge roleBadge--${teamUser.role.toLowerCase()}`}>
                            {getRoleLabel(teamUser.role, language)}
                          </span>
                        )}
                        <span className={`statusBadge ${teamUser.enabled ? "statusBadge--completed" : "statusBadge--cancelled"}`}>
                          {teamUser.enabled ? t("common.enabled") : t("common.disabled")}
                        </span>
                      </div>

                      {isOwner ? (
                        <div className="teamMemberActions">
                          <button className="ghostButton" type="button" onClick={() => openEditForm(teamUser)}>
                            {t("common.edit")}
                          </button>
                          <button
                            className={teamUser.enabled ? "dangerButton" : "secondaryButton"}
                            type="button"
                            onClick={() => handleEnabledChange(teamUser, !teamUser.enabled)}
                            disabled={updatingId === teamUser.id || isSelf}
                          >
                            {teamUser.enabled ? t("team.disable") : t("team.enable")}
                          </button>
                        </div>
                      ) : null}
                    </div>
                  </div>

                  <div className="teamEmployeeTelegramCard">
                    <div className="teamEmployeeSectionHeader">
                      <span>{t("team.telegramStatus")}</span>
                      <TelegramStatusCard teamUser={teamUser} />
                    </div>
                    {isOwner ? (
                      !teamUser.telegramLinked ? (
                        <div className="teamMemberTelegramActions">
                          {teamUser.telegramInvitePending && teamUser.telegramInviteLink ? (
                            <>
                              <button className="ghostButton" type="button" onClick={() => handleCopyTelegramInvite(teamUser)}>
                                {t("team.copyInvite")}
                              </button>
                              <button
                                className="secondaryButton"
                                type="button"
                                onClick={() => handleGenerateTelegramInvite(teamUser, true)}
                                disabled={updatingId === teamUser.id}
                              >
                                {t("team.regenerateInvite")}
                              </button>
                            </>
                          ) : (
                            <button
                              className="secondaryButton"
                              type="button"
                              onClick={() => handleGenerateTelegramInvite(teamUser)}
                              disabled={updatingId === teamUser.id}
                            >
                              {t("team.generateInvite")}
                            </button>
                          )}
                        </div>
                      ) : null
                    ) : null}
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>

      {/* ── Add/edit user modal ── */}
      {isFormOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeForm}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="user-form-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{formMode === "edit" ? t("team.editUser") : t("team.newUser")}</p>
                <h3 id="user-form-title">{formMode === "edit" ? t("team.editMember") : t("team.addMemberTitle")}</h3>
              </div>
              <button className="iconButton" type="button" onClick={closeForm} aria-label={t("common.close")}>×</button>
            </div>
            <form className="entityForm" onSubmit={handleFormSubmit}>
              <FormError message={formError} />
              <label>
                <span>{t("auth.fullName")} <span className="requiredMark">*</span></span>
                <input value={form.fullName} onChange={(event) => setFormValue("fullName", event.target.value)} required minLength={2} maxLength={120} />
              </label>
              <label>
                <span>{t("auth.email")} <span className="requiredMark">*</span></span>
                <input type="email" value={form.email} onChange={(event) => setFormValue("email", event.target.value)} required />
              </label>
              <label>
                <span>{t("team.telegramUsername")}</span>
                <input value={form.telegramUsername} onChange={(event) => setFormValue("telegramUsername", event.target.value)} placeholder="@username" maxLength={255} />
                <span className="helperText">{t("team.telegramUsernameHelper")}</span>
              </label>
              {formMode === "create" ? (
                <>
                  <label>
                    <span>{t("team.initialPassword")} <span className="requiredMark">*</span></span>
                    <input type="password" value={form.password} onChange={(event) => setFormValue("password", event.target.value)} required minLength={8} />
                    <span className="helperText">{t("team.initialPasswordHelper")}</span>
                  </label>
                  <label>
                    {t("team.role")}
                    <select value={form.role} onChange={(event) => setFormValue("role", event.target.value)}>
                      {editableRoles.map((role) => (
                        <option key={role} value={role}>{getRoleLabel(role, language)}</option>
                      ))}
                    </select>
                  </label>
                </>
              ) : null}
              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeForm} disabled={isSaving}>{t("common.cancel")}</button>
                <button className="primaryButton" type="submit" disabled={isSaving}>
                  {isSaving ? <Spinner label={t("common.saving")} /> : t("team.saveUser")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}
    </section>
  );

  function setFormValue(field: keyof UserFormState, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }
}

// ── Telegram status card ──────────────────────────────────
function TelegramStatusCard({ teamUser }: { teamUser: TeamUser }) {
  const { language, t } = useLanguage();

  if (teamUser.telegramLinked) {
    const displayName = [teamUser.telegramFirstName, teamUser.telegramLastName].filter(Boolean).join(" ");
    const identity = [
      teamUser.telegramUsername ? `@${teamUser.telegramUsername}` : null,
      displayName || null
    ].filter(Boolean).join(" · ");
    return (
      <div className="teamMemberTelegramStatus">
        <span className="statusBadge statusBadge--completed">{t("team.telegramLinked")}</span>
        {identity ? <span className="teamMemberTelegramId">{identity}</span> : null}
      </div>
    );
  }

  if (teamUser.telegramInvitePending) {
    return (
      <div className="teamMemberTelegramStatus">
        <span className="statusBadge statusBadge--ready">{t("team.telegramInvitePending")}</span>
        {teamUser.telegramInviteExpiresAt ? (
          <span className="teamMemberTelegramExpiry">
            {t("team.telegramInviteExpires", {
              date: formatDisplayDate(teamUser.telegramInviteExpiresAt, language, { dateStyle: "short" })
            })}
          </span>
        ) : null}
      </div>
    );
  }

  return (
    <div className="teamMemberTelegramStatus">
      <span className="statusBadge statusBadge--neutral">{t("team.telegramNotLinked")}</span>
      {teamUser.telegramUsername ? <span className="teamMemberTelegramId">@{teamUser.telegramUsername}</span> : null}
    </div>
  );
}

// ── Helpers ───────────────────────────────────────────────
function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

function validateForm(form: UserFormState, mode: FormMode, t: (key: string) => string): string | null {
  if (form.fullName.trim().length < 2) return t("team.fullNameValidation");
  if (!form.email.trim()) return t("team.emailRequired");
  if (mode === "create" && form.password.length < 8) return t("team.passwordValidation");
  return null;
}

async function copyText(value: string) {
  if (navigator.clipboard) {
    await navigator.clipboard.writeText(value);
    return;
  }
  const textarea = document.createElement("textarea");
  textarea.value = value;
  textarea.style.position = "fixed";
  textarea.style.opacity = "0";
  document.body.appendChild(textarea);
  textarea.focus();
  textarea.select();
  document.execCommand("copy");
  document.body.removeChild(textarea);
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) return error.details.map((detail) => `${detail.field}: ${detail.message}`).join(" ");
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}
