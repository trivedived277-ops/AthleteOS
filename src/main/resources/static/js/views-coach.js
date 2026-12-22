'use strict';

window.AOSViews = window.AOSViews || {};

window.AOSViews.coach = (() => {
  const {
    el, api, notify, bindForm, fmtDate, fmtDateTime, fmtNumber, toInputDateTime,
    badge, kpiCard, emptyState, buildTable, renderWeeklyBarChart, renderMeterBars, openModal, closeModal
  } = window.AOS;
  const { openTournamentDetail, renderPasswordPanel } = window.AOSViews.shared;

  function render(root, section, dashboard, user, sports, refresh) {
    if (section === 'athletes') return renderAthletes(root, dashboard, refresh);
    if (section === 'tournaments') return renderTournaments(root, dashboard, sports, refresh);
    if (section === 'profile') return renderProfile(root, dashboard, user, refresh);
    return renderOverview(root, dashboard, user, refresh);
  }

  function renderOverview(root, d, user, refresh) {
    const scopeLabel = d.adminView
      ? 'ADMIN OVERSIGHT MODE'
      : d.profile ? `${d.profile.sportName} · COACH HQ` : 'COACH HQ';

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: scopeLabel }),
          el('h1', { class: 'page-title' }, 'Lead the ', el('em', { text: 'roster.' })),
          el('p', { class: 'page-subtitle', text: `Welcome, ${user.fullName}. Manage athletes, training programs, and competition entries.` })
        )
      ),
      el('div', { class: 'kpi-grid stagger' },
        kpiCard('Athletes', fmtNumber(d.assignedAthletesCount), d.adminView ? 'All platform athletes' : 'Assigned to you'),
        kpiCard('Total Sessions', fmtNumber(d.totalSessionsCount), `${d.completedSessionsCount} completed`),
        kpiCard('Active Events', fmtNumber(d.activeTournamentsCount), `${d.tournaments.length} total tournaments`),
        kpiCard('Pending Entries', fmtNumber(d.pendingRegistrationsCount), 'Awaiting review')
      ),
      el('div', { class: 'grid-2' },
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Roster Snapshot' }),
            el('span', { class: 'panel-note', text: 'Click View to manage' })
          ),
          buildTable(['Athlete', 'Sport', 'Sessions', 'Minutes', 'Action'],
            d.athletes.slice(0, 8).map(a => [
              el('div', {}, el('div', { class: 'cell-primary', text: a.fullName }), el('div', { class: 'cell-sub', text: a.experienceLevel })),
              a.sportName,
              `${a.completedSessions}/${a.totalSessions}`,
              `${fmtNumber(a.completedMinutes)} min`,
              el('button', {
                class: 'btn btn-secondary btn-sm', text: 'View',
                onClick: () => openAthleteDetail(a.athleteId, refresh)
              })
            ])
          )
        ),
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Recent Team Training' }),
            el('span', { class: 'panel-note', text: 'Latest 10 sessions' })
          ),
          buildTable(['Athlete', 'Session', 'Status', 'Action'],
            d.recentSessions.slice(0, 10).map(s => [
              el('span', { class: 'cell-primary', text: s.athleteName }),
              el('div', {}, el('div', { text: s.title }), el('div', { class: 'cell-sub', text: `${fmtDateTime(s.sessionDate)} · ${s.durationMinutes} min` })),
              badge(s.status),
              s.status === 'SCHEDULED'
                ? el('button', {
                    class: 'btn btn-success btn-sm', text: 'Complete',
                    onClick: async () => {
                      try { await api(`/api/coach/training/${s.id}/complete`, { method: 'POST', body: {} }); notify('Session marked complete.', 'success'); await refresh(); }
                      catch (e) { notify(e.message, 'error'); }
                    }
                  })
                : el('span', { class: 'cell-sub', text: '—' })
            ])
          )
        )
      )
    );
  }

  async function openAthleteDetail(athleteId, refreshParent) {
    try {
      const detail = await api(`/api/coach/athletes/${athleteId}`);
      const a = detail.athlete;

      const assignForm = el('form', {},
        el('div', { class: 'form-grid-2' },
          el('label', {}, 'Session title', el('input', { name: 'title', required: true, maxlength: 150, placeholder: 'Strength & Conditioning' })),
          el('label', {}, 'Date & time', el('input', { name: 'sessionDate', type: 'datetime-local', required: true }))
        ),
        el('div', { class: 'form-grid-2' },
          el('label', {}, 'Minutes', el('input', { name: 'durationMinutes', type: 'number', min: 1, max: 1440, value: 60, required: true })),
          el('label', {}, 'Intensity',
            el('select', { name: 'intensity' },
              ['LOW', 'MEDIUM', 'HIGH'].map(lvl => el('option', { value: lvl, text: lvl, selected: lvl === 'MEDIUM' }))
            )
          )
        ),
        el('label', {}, 'Coaching notes', el('textarea', { name: 'description', maxlength: 1000 })),
        el('button', { type: 'submit', class: 'btn btn-primary btn-sm', text: 'Assign training session' })
      );
      bindForm(assignForm, async data => {
        data.durationMinutes = Number(data.durationMinutes);
        await api(`/api/coach/athletes/${athleteId}/training`, { method: 'POST', body: data });
        notify('Training assigned.', 'success');
        await refreshParent();
        await openAthleteDetail(athleteId, refreshParent);
      });

      const metricForm = el('form', {},
        el('div', { class: 'form-grid-2' },
          el('label', {}, 'Metric name', el('input', { name: 'metricName', required: true, maxlength: 100, placeholder: 'Bench Press 1RM' })),
          el('label', {}, 'Recorded at', el('input', { name: 'recordedAt', type: 'datetime-local', required: true }))
        ),
        el('div', { class: 'form-grid-2' },
          el('label', {}, 'Value', el('input', { name: 'metricValue', type: 'number', step: '0.0001', required: true })),
          el('label', {}, 'Unit', el('input', { name: 'unit', required: true, maxlength: 30, placeholder: 'kg' }))
        ),
        el('label', {}, 'Notes', el('input', { name: 'notes', maxlength: 500 })),
        el('button', { type: 'submit', class: 'btn btn-secondary btn-sm', text: 'Record metric' })
      );
      bindForm(metricForm, async data => {
        await api(`/api/coach/athletes/${athleteId}/performance`, { method: 'POST', body: data });
        notify('Performance metric recorded.', 'success');
        await refreshParent();
        await openAthleteDetail(athleteId, refreshParent);
      });

      const body = el('div', {},
        el('div', { class: 'metric-chip-grid' },
          el('div', { class: 'metric-chip' }, el('small', { text: 'Sport' }), el('strong', { text: a.sportName })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Level' }), el('strong', { text: a.experienceLevel })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Completed' }), el('strong', { text: `${a.completedSessions}/${a.totalSessions}` })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Volume' }), el('strong', { text: `${fmtNumber(a.completedMinutes)} min` }))
        ),
        el('div', { class: 'grid-charts', style: 'margin-top:10px' },
          el('div', {}, el('h3', { style: 'margin:0 0 8px', text: '8-Week Load' }), renderWeeklyBarChart(detail.analytics.weeklyTrend)),
          el('div', {}, el('h3', { style: 'margin:0 0 8px', text: 'Intensity Mix' }), renderMeterBars(detail.analytics.minutesByIntensity))
        ),
        el('div', { class: 'grid-2', style: 'margin-top:14px' },
          el('div', { class: 'panel', style: 'margin:0;background:var(--obsidian-soft)' },
            el('h3', { style: 'margin:0 0 10px', text: 'Assign Training' }), assignForm
          ),
          el('div', { class: 'panel', style: 'margin:0;background:var(--obsidian-soft)' },
            el('h3', { style: 'margin:0 0 10px', text: 'Log Performance' }), metricForm
          )
        ),
        el('h3', { style: 'margin:18px 0 10px', text: 'Training History' }),
        buildTable(['Session', 'Date', 'Minutes', 'Status', 'Action'],
          detail.training.slice(0, 12).map(s => [
            el('span', { class: 'cell-primary', text: s.title }),
            fmtDateTime(s.sessionDate),
            s.durationMinutes,
            badge(s.status),
            s.status === 'SCHEDULED'
              ? el('div', { class: 'actions-row' },
                  el('button', {
                    class: 'btn btn-success btn-sm', text: 'Complete',
                    onClick: async () => {
                      await api(`/api/coach/training/${s.id}/complete`, { method: 'POST', body: {} });
                      await refreshParent();
                      await openAthleteDetail(athleteId, refreshParent);
                    }
                  }),
                  el('button', {
                    class: 'btn btn-ghost btn-sm', text: 'Cancel',
                    onClick: async () => {
                      await api(`/api/coach/training/${s.id}/cancel`, { method: 'POST', body: {} });
                      await refreshParent();
                      await openAthleteDetail(athleteId, refreshParent);
                    }
                  })
                )
              : '—'
          ])
        )
      );

      openModal(a.fullName, a.email, body);
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  function renderAthletes(root, d, refresh) {
    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'ROSTER MANAGEMENT' }),
          el('h1', { class: 'page-title' }, 'Your ', el('em', { text: 'Athletes.' })),
          el('p', { class: 'page-subtitle', text: 'Inspect analytics, assign structured training plans, and log benchmark metrics.' })
        )
      ),
      el('section', { class: 'panel reveal' },
        buildTable(['Athlete', 'Sport', 'Level', 'Sessions', 'Minutes', 'Metrics', 'Events', 'Action'],
          d.athletes.map(a => [
            el('div', {}, el('div', { class: 'cell-primary', text: a.fullName }), el('div', { class: 'cell-sub', text: a.email })),
            a.sportName,
            badge(a.experienceLevel, 'badge-neutral'),
            `${a.completedSessions}/${a.totalSessions}`,
            `${fmtNumber(a.completedMinutes)} min`,
            a.performanceCount,
            a.tournamentCount,
            el('button', {
              class: 'btn btn-primary btn-sm', text: 'Manage',
              onClick: () => openAthleteDetail(a.athleteId, refresh)
            })
          ])
        )
      )
    );
  }

  async function openRegistrationsModal(tournament, refreshParent) {
    try {
      const regs = await api(`/api/coach/tournaments/${tournament.id}/registrations`);
      const body = regs.length
        ? el('div', {},
            buildTable(['Athlete', 'Status', 'Registered', 'Result', 'Actions'],
              regs.map(r => {
                const resText = r.result
                  ? `#${r.result.rankingPosition || '—'} · ${fmtNumber(r.result.score)}`
                  : '—';
                return [
                  el('div', {}, el('div', { class: 'cell-primary', text: r.athleteName }), el('div', { class: 'cell-sub', text: r.athleteEmail })),
                  badge(r.status),
                  fmtDateTime(r.registeredAt),
                  resText,
                  el('div', { class: 'actions-row' },
                    r.status === 'PENDING' ? el('button', {
                      class: 'btn btn-success btn-sm', text: 'Approve',
                      onClick: async () => {
                        try {
                          await api(`/api/coach/registrations/${r.id}`, { method: 'PATCH', body: { status: 'APPROVED' } });
                          notify('Registration approved.', 'success');
                          await refreshParent();
                          await openRegistrationsModal(tournament, refreshParent);
                        } catch (e) { notify(e.message, 'error'); }
                      }
                    }) : null,
                    r.status === 'PENDING' ? el('button', {
                      class: 'btn btn-danger btn-sm', text: 'Reject',
                      onClick: async () => {
                        try {
                          await api(`/api/coach/registrations/${r.id}`, { method: 'PATCH', body: { status: 'REJECTED' } });
                          notify('Registration rejected.');
                          await refreshParent();
                          await openRegistrationsModal(tournament, refreshParent);
                        } catch (e) { notify(e.message, 'error'); }
                      }
                    }) : null,
                    r.status === 'APPROVED' ? el('button', {
                      class: 'btn btn-primary btn-sm', text: r.result ? 'Edit result' : 'Post result',
                      onClick: () => openResultModal(r, tournament, refreshParent)
                    }) : null
                  )
                ];
              })
            )
          )
        : emptyState('No athletes have registered for this tournament yet.');
      openModal(`Registrations · ${tournament.name}`, `${tournament.registeredCount}/${tournament.maxParticipants} registered`, body);
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  function openResultModal(reg, tournament, refreshParent) {
    const existing = reg.result || {};
    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Score', el('input', { name: 'score', type: 'number', step: '0.0001', value: existing.score ?? '' })),
        el('label', {}, 'Ranking position', el('input', { name: 'rankingPosition', type: 'number', min: 1, value: existing.rankingPosition ?? '' }))
      ),
      el('label', {}, 'Remarks', el('textarea', { name: 'remarks', maxlength: 500 }, existing.remarks || '')),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Save official result' })
    );
    bindForm(form, async data => {
      const payload = {
        score: data.score === '' ? null : Number(data.score),
        rankingPosition: data.rankingPosition === '' ? null : Number(data.rankingPosition),
        remarks: data.remarks || null
      };
      await api(`/api/coach/registrations/${reg.id}/result`, { method: 'POST', body: payload });
      notify('Official result saved.', 'success');
      await refreshParent();
      await openRegistrationsModal(tournament, refreshParent);
    });
    openModal(`Result for ${reg.athleteName}`, tournament.name, form);
  }

  function openEditTournamentModal(t, refreshParent) {
    const form = el('form', {},
      el('label', {}, 'Tournament name', el('input', { name: 'name', value: t.name, maxlength: 150, required: true })),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Venue', el('input', { name: 'venue', value: t.venue || '', maxlength: 255 })),
        el('label', {}, 'Status',
          el('select', { name: 'status' },
            ['UPCOMING', 'ONGOING', 'COMPLETED', 'CANCELLED'].map(s => el('option', { value: s, text: s, selected: t.status === s }))
          )
        )
      ),
      el('div', { class: 'form-grid-3' },
        el('label', {}, 'Start date', el('input', { name: 'startDate', type: 'date', value: fmtDate(t.startDate), required: true })),
        el('label', {}, 'End date', el('input', { name: 'endDate', type: 'date', value: fmtDate(t.endDate), required: true })),
        el('label', {}, 'Max participants', el('input', { name: 'maxParticipants', type: 'number', min: 1, max: 10000, value: t.maxParticipants, required: true }))
      ),
      el('label', {}, 'Registration deadline', el('input', { name: 'registrationDeadline', type: 'datetime-local', value: toInputDateTime(t.registrationDeadline), required: true })),
      el('label', {}, 'Description', el('textarea', { name: 'description', maxlength: 1000 }, t.description || '')),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Update tournament' })
    );
    bindForm(form, async data => {
      data.maxParticipants = Number(data.maxParticipants);
      await api(`/api/coach/tournaments/${t.id}`, { method: 'PUT', body: data });
      closeModal();
      notify('Tournament updated.', 'success');
      await refreshParent();
    });
    openModal('Edit Tournament', t.sportName, form);
  }

  function renderTournaments(root, d, sports, refresh) {
    const sportOptions = d.profile && !d.adminView
      ? sports.filter(s => s.id === d.profile.sportId)
      : sports;

    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Tournament name', el('input', { name: 'name', required: true, maxlength: 150, placeholder: 'Autumn Open Championship' })),
        el('label', {}, 'Sport',
          el('select', { name: 'sportId', required: true },
            sportOptions.map(s => el('option', { value: s.id, text: s.name }))
          )
        )
      ),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Venue', el('input', { name: 'venue', maxlength: 255, placeholder: 'National Arena' })),
        el('label', {}, 'Max participants', el('input', { name: 'maxParticipants', type: 'number', min: 1, max: 10000, value: 32, required: true }))
      ),
      el('div', { class: 'form-grid-3' },
        el('label', {}, 'Start date', el('input', { name: 'startDate', type: 'date', required: true })),
        el('label', {}, 'End date', el('input', { name: 'endDate', type: 'date', required: true })),
        el('label', {}, 'Registration deadline', el('input', { name: 'registrationDeadline', type: 'datetime-local', required: true }))
      ),
      el('label', {}, 'Description', el('textarea', { name: 'description', maxlength: 1000 })),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Create tournament' })
    );

    bindForm(form, async (data, f) => {
      data.sportId = Number(data.sportId);
      data.maxParticipants = Number(data.maxParticipants);
      await api('/api/coach/tournaments', { method: 'POST', body: data });
      f.reset();
      notify('Tournament created.', 'success');
      await refresh();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'TOURNAMENT OPERATIONS' }),
          el('h1', { class: 'page-title' }, 'Manage ', el('em', { text: 'Competitions.' })),
          el('p', { class: 'page-subtitle', text: 'Create events, approve registrations, and publish official standings.' })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Create New Tournament' })),
        form
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Tournaments' })),
        buildTable(['Tournament', 'Sport', 'Dates', 'Filled', 'Status', 'Actions'],
          d.tournaments.map(t => [
            el('div', {}, el('div', { class: 'cell-primary', text: t.name }), t.venue ? el('div', { class: 'cell-sub', text: t.venue }) : null),
            t.sportName,
            `${fmtDate(t.startDate)} → ${fmtDate(t.endDate)}`,
            `${t.registeredCount}/${t.maxParticipants}`,
            badge(t.status),
            el('div', { class: 'actions-row' },
              el('button', { class: 'btn btn-primary btn-sm', text: 'Entries & Results', onClick: () => openRegistrationsModal(t, refresh) }),
              el('button', { class: 'btn btn-secondary btn-sm', text: 'Edit', onClick: () => openEditTournamentModal(t, refresh) }),
              el('button', { class: 'btn btn-ghost btn-sm', text: 'Standings', onClick: () => openTournamentDetail(t.id) })
            )
          ])
        )
      )
    );
  }

  function renderProfile(root, d, user, refresh) {
    const profilePanel = d.profile
      ? (() => {
          const form = el('form', {},
            el('div', { class: 'form-grid-2' },
              el('label', {}, 'Full name', el('input', { value: user.fullName, disabled: true })),
              el('label', {}, 'Sport', el('input', { value: d.profile.sportName, disabled: true }))
            ),
            el('div', { class: 'form-grid-2' },
              el('label', {}, 'Experience years', el('input', { name: 'experienceYears', type: 'number', min: 0, max: 80, value: d.profile.experienceYears, required: true })),
              el('label', {}, 'Specialization', el('input', { name: 'specialization', maxlength: 150, value: d.profile.specialization || '' }))
            ),
            el('label', {}, 'Bio', el('textarea', { name: 'bio', maxlength: 500 }, d.profile.bio || '')),
            el('button', { type: 'submit', class: 'btn btn-primary', text: 'Save coach profile' })
          );
          bindForm(form, async data => {
            data.experienceYears = Number(data.experienceYears);
            await api('/api/coach/profile', { method: 'PUT', body: data });
            notify('Coach profile updated.', 'success');
            await refresh();
          });
          return el('section', { class: 'panel' },
            el('div', { class: 'panel-head' }, el('h2', { text: 'Coach Profile' })),
            form
          );
        })()
      : el('section', { class: 'panel' },
          el('h2', { text: 'Coach Profile' }),
          emptyState('You are viewing this dashboard with an Administrator account.')
        );

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'PROFILE & SECURITY' }),
          el('h1', { class: 'page-title' }, 'Account ', el('em', { text: 'Settings.' }))
        )
      ),
      el('div', { class: 'grid-2' }, profilePanel, renderPasswordPanel())
    );
  }

  return { render };
})();
