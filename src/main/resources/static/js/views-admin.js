'use strict';

window.AOSViews = window.AOSViews || {};

window.AOSViews.admin = (() => {
  const {
    el, api, notify, bindForm, fmtDate, fmtDateTime, fmtNumber,
    badge, kpiCard, emptyState, buildTable, renderMeterBars
  } = window.AOS;
  const { openTournamentDetail, renderPasswordPanel } = window.AOSViews.shared;

  async function render(root, section, dashboard, user, sports, refresh) {
    if (section === 'users') return renderUsers(root, user, sports, refresh);
    if (section === 'assignments') return renderAssignments(root, refresh);
    if (section === 'sports') return renderSports(root, sports, refresh);
    if (section === 'tournaments') return renderTournaments(root, refresh);
    if (section === 'audit') return renderAuditLogs(root);
    if (section === 'security') return renderSecurity(root);
    return renderOverview(root, dashboard, user);
  }

  function renderOverview(root, d, user) {
    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'SYSTEM GOVERNANCE' }),
          el('h1', { class: 'page-title' }, 'Command ', el('em', { text: 'Center.' })),
          el('p', { class: 'page-subtitle', text: `Signed in as ${user.fullName}. Platform telemetry, access governance, and audit health.` })
        )
      ),
      el('div', { class: 'kpi-grid stagger' },
        kpiCard('Total Users', fmtNumber(d.totalUsers), `${d.activeUsers} active accounts`),
        kpiCard('Athletes', fmtNumber(d.totalAthletes), `${d.totalCoaches} coaches`),
        kpiCard('Sports', fmtNumber(d.totalSports), 'Configured disciplines'),
        kpiCard('Tournaments', fmtNumber(d.totalTournaments), `${d.upcomingTournaments} upcoming`),
        kpiCard('Pending Entries', fmtNumber(d.pendingRegistrations), `${d.totalRegistrations} total`),
        kpiCard('Completed Sessions', fmtNumber(d.completedTrainingSessions), `${d.totalPerformanceRecords} metrics logged`)
      ),
      el('div', { class: 'grid-2' },
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' }, el('h2', { text: 'Users by Role' })),
          renderMeterBars(d.usersByRole)
        ),
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' }, el('h2', { text: 'Athletes by Sport' })),
          renderMeterBars(d.athletesBySport, 'meter-fill-success')
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'Recent Audit Activity' }),
          el('span', { class: 'panel-note', text: 'Latest security & domain events' })
        ),
        buildTable(['Time', 'Actor', 'Action', 'Resource', 'Outcome'],
          d.recentAuditLogs.slice(0, 12).map(l => [
            fmtDateTime(l.createdAt),
            l.userEmail,
            el('span', { class: 'cell-primary', text: l.action }),
            l.resourceType ? `${l.resourceType}${l.resourceId ? ' #' + l.resourceId : ''}` : '—',
            badge(l.outcome)
          ])
        )
      )
    );
  }

  async function renderUsers(root, currentUser, sports, refreshAll) {
    const users = await api('/api/admin/users');
    const roleSelect = el('select', { name: 'role' },
      ['ROLE_COACH', 'ROLE_ATHLETE', 'ROLE_ADMIN'].map(r => el('option', { value: r, text: r.replace('ROLE_', '') }))
    );
    const sportWrap = el('label', {}, 'Sport',
      el('select', { name: 'sportId' },
        sports.map(s => el('option', { value: s.id, text: s.name }))
      )
    );
    const expWrap = el('label', {}, 'Coaching experience (years)',
      el('input', { name: 'experienceYears', type: 'number', min: 0, max: 80, value: 3 })
    );
    const specWrap = el('label', {}, 'Specialization',
      el('input', { name: 'specialization', maxlength: 150, placeholder: 'Strength, Tactics...' })
    );

    function toggleRoleFields() {
      const role = roleSelect.value;
      sportWrap.hidden = role === 'ROLE_ADMIN';
      expWrap.hidden = role !== 'ROLE_COACH';
      specWrap.hidden = role !== 'ROLE_COACH';
    }
    roleSelect.addEventListener('change', toggleRoleFields);
    toggleRoleFields();

    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Full name', el('input', { name: 'fullName', required: true, minlength: 2, maxlength: 120 })),
        el('label', {}, 'Email', el('input', { name: 'email', type: 'email', required: true, maxlength: 254 }))
      ),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Initial password (12–64 chars)', el('input', { name: 'password', type: 'password', required: true, minlength: 12, maxlength: 64 })),
        el('label', {}, 'Role', roleSelect)
      ),
      el('div', { class: 'form-grid-3' }, sportWrap, expWrap, specWrap),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Create account' })
    );

    bindForm(form, async (data, f) => {
      const payload = {
        fullName: data.fullName,
        email: data.email,
        password: data.password,
        role: data.role,
        sportId: data.role === 'ROLE_ADMIN' ? null : Number(data.sportId),
        experienceYears: data.role === 'ROLE_COACH' ? Number(data.experienceYears || 0) : null,
        specialization: data.role === 'ROLE_COACH' ? data.specialization || null : null
      };
      await api('/api/admin/users', { method: 'POST', body: payload });
      f.reset();
      toggleRoleFields();
      notify('Account created successfully.', 'success');
      await refreshAll();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'ACCESS MANAGEMENT' }),
          el('h1', { class: 'page-title' }, 'User ', el('em', { text: 'Directory.' })),
          el('p', { class: 'page-subtitle', text: 'Provision coach, athlete, and administrator accounts and control access status.' })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Provision Account' })),
        form
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'All Users' }),
          el('span', { class: 'panel-note', text: `${users.length} account(s)` })
        ),
        buildTable(['User', 'Roles', 'Sport', 'Status', 'Created', 'Action'],
          users.map(u => [
            el('div', {}, el('div', { class: 'cell-primary', text: u.fullName }), el('div', { class: 'cell-sub', text: u.email })),
            el('div', { class: 'actions-row' }, u.roles.map(r => badge(r))),
            u.sportName || '—',
            badge(u.enabled ? 'APPROVED' : 'DISABLED', u.enabled ? 'badge-success' : 'badge-danger'),
            fmtDate(u.createdAt),
            u.id === currentUser.id
              ? el('span', { class: 'cell-sub', text: 'Current user' })
              : el('button', {
                  class: `btn btn-sm ${u.enabled ? 'btn-danger' : 'btn-success'}`,
                  text: u.enabled ? 'Disable' : 'Enable',
                  onClick: async () => {
                    try {
                      await api(`/api/admin/users/${u.id}/status`, { method: 'PATCH', body: { enabled: !u.enabled } });
                      notify(`Account ${u.enabled ? 'disabled' : 'enabled'}.`, 'success');
                      await refreshAll();
                    } catch (e) { notify(e.message, 'error'); }
                  }
                })
          ])
        )
      )
    );
  }

  async function renderAssignments(root, refreshAll) {
    const [assignments, users] = await Promise.all([
      api('/api/admin/assignments'),
      api('/api/admin/users')
    ]);
    const coaches = users.filter(u => u.coachId);
    const athletes = users.filter(u => u.athleteId);

    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Coach',
          el('select', { name: 'coachId', required: true },
            coaches.map(c => el('option', { value: c.coachId, text: `${c.fullName} (${c.sportName || 'Coach'})` }))
          )
        ),
        el('label', {}, 'Athlete',
          el('select', { name: 'athleteId', required: true },
            athletes.map(a => el('option', { value: a.athleteId, text: `${a.fullName} (${a.sportName || 'Athlete'})` }))
          )
        )
      ),
      el('button', { type: 'submit', class: 'btn btn-primary', disabled: !coaches.length || !athletes.length, text: 'Assign coach to athlete' })
    );

    bindForm(form, async data => {
      await api('/api/admin/assignments', {
        method: 'POST',
        body: { coachId: Number(data.coachId), athleteId: Number(data.athleteId) }
      });
      notify('Coach assigned to athlete.', 'success');
      await refreshAll();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'TEAM STRUCTURE' }),
          el('h1', { class: 'page-title' }, 'Coach ', el('em', { text: 'Assignments.' }))
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Link Coach & Athlete' })),
        !coaches.length || !athletes.length
          ? emptyState('Create at least one coach account and one athlete account to establish assignments.')
          : form
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Active Assignments' })),
        buildTable(['Coach', 'Athlete', 'Sport', 'Assigned', 'Action'],
          assignments.map(a => [
            el('div', {}, el('div', { class: 'cell-primary', text: a.coachName }), el('div', { class: 'cell-sub', text: a.coachEmail })),
            el('div', {}, el('div', { class: 'cell-primary', text: a.athleteName }), el('div', { class: 'cell-sub', text: a.athleteEmail })),
            a.sportName,
            fmtDateTime(a.assignedAt),
            el('button', {
              class: 'btn btn-danger btn-sm', text: 'Remove',
              onClick: async () => {
                try {
                  await api(`/api/admin/assignments/${a.coachId}/${a.athleteId}`, { method: 'DELETE' });
                  notify('Assignment removed.');
                  await refreshAll();
                } catch (e) { notify(e.message, 'error'); }
              }
            })
          ])
        )
      )
    );
  }

  function renderSports(root, sports, refreshAll) {
    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Sport name', el('input', { name: 'name', required: true, maxlength: 100, placeholder: 'e.g., Rowing' })),
        el('label', {}, 'Description', el('input', { name: 'description', maxlength: 500, placeholder: 'Competitive endurance sport' }))
      ),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Add sport' })
    );

    bindForm(form, async (data, f) => {
      await api('/api/admin/sports', { method: 'POST', body: data });
      f.reset();
      notify('Sport added.', 'success');
      await refreshAll();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'DISCIPLINE CATALOG' }),
          el('h1', { class: 'page-title' }, 'Manage ', el('em', { text: 'Sports.' }))
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Add Sport' })),
        form
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Configured Sports' })),
        buildTable(['Sport', 'Description', 'Action'],
          sports.map(s => [
            el('span', { class: 'cell-primary', text: s.name }),
            s.description || '—',
            el('button', {
              class: 'btn btn-danger btn-sm', text: 'Delete',
              onClick: async () => {
                try {
                  await api(`/api/admin/sports/${s.id}`, { method: 'DELETE' });
                  notify('Sport removed.');
                  await refreshAll();
                } catch (e) { notify(e.message, 'error'); }
              }
            })
          ])
        )
      )
    );
  }

  async function renderTournaments(root, refreshAll) {
    const list = await api('/api/admin/tournaments');
    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'COMPETITION OVERSIGHT' }),
          el('h1', { class: 'page-title' }, 'All ', el('em', { text: 'Tournaments.' }))
        )
      ),
      el('section', { class: 'panel reveal' },
        buildTable(['Tournament', 'Sport', 'Dates', 'Filled', 'Status', 'Actions'],
          list.map(t => [
            el('div', {}, el('div', { class: 'cell-primary', text: t.name }), t.venue ? el('div', { class: 'cell-sub', text: t.venue }) : null),
            t.sportName,
            `${fmtDate(t.startDate)} → ${fmtDate(t.endDate)}`,
            `${t.registeredCount}/${t.maxParticipants}`,
            badge(t.status),
            el('div', { class: 'actions-row' },
              el('button', { class: 'btn btn-secondary btn-sm', text: 'View', onClick: () => openTournamentDetail(t.id) }),
              el('button', {
                class: 'btn btn-danger btn-sm', text: 'Delete',
                onClick: async () => {
                  try {
                    await api(`/api/admin/tournaments/${t.id}`, { method: 'DELETE' });
                    notify('Tournament deleted.');
                    await refreshAll();
                  } catch (e) { notify(e.message, 'error'); }
                }
              })
            )
          ])
        )
      )
    );
  }

  async function renderAuditLogs(root) {
    const tableHost = el('div', {});
    const outcomeSelect = el('select', { 'aria-label': 'Filter outcome' },
      el('option', { value: '', text: 'All outcomes' }),
      el('option', { value: 'SUCCESS', text: 'SUCCESS' }),
      el('option', { value: 'FAILURE', text: 'FAILURE' })
    );
    const actionInput = el('input', { placeholder: 'e.g., LOGIN, TOURNAMENT' });

    async function load() {
      const p = new URLSearchParams();
      if (outcomeSelect.value) p.set('outcome', outcomeSelect.value);
      if (actionInput.value.trim()) p.set('action', actionInput.value.trim());
      const logs = await api('/api/admin/audit-logs' + (p.toString() ? `?${p}` : ''));
      tableHost.replaceChildren(
        buildTable(['Time', 'Actor', 'Action', 'Resource', 'Outcome'],
          logs.map(l => [
            fmtDateTime(l.createdAt),
            l.userEmail,
            el('span', { class: 'cell-primary', text: l.action }),
            l.resourceType ? `${l.resourceType}${l.resourceId ? ' #' + l.resourceId : ''}` : '—',
            badge(l.outcome)
          ])
        )
      );
    }

    const filterBtn = el('button', { class: 'btn btn-secondary', text: 'Apply filter', onClick: () => load().catch(e => notify(e.message, 'error')) });
    outcomeSelect.addEventListener('change', () => load().catch(e => notify(e.message, 'error')));

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'SECURITY TELEMETRY' }),
          el('h1', { class: 'page-title' }, 'Audit ', el('em', { text: 'Trail.' }))
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'filter-bar' },
          el('label', {}, 'Outcome', outcomeSelect),
          el('label', {}, 'Action contains', actionInput),
          filterBtn
        ),
        tableHost
      )
    );
    await load();
  }

  function renderSecurity(root) {
    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'ACCOUNT SECURITY' }),
          el('h1', { class: 'page-title' }, 'Security ', el('em', { text: 'Controls.' }))
        )
      ),
      renderPasswordPanel()
    );
  }

  return { render };
})();
