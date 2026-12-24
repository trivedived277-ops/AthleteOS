'use strict';

window.AOSViews = window.AOSViews || {};

window.AOSViews.athlete = (() => {
  const {
    el, api, notify, bindForm, fmtDate, fmtDateTime, fmtNumber, toInputDateTime,
    badge, kpiCard, rankPill, emptyState, buildTable,
    renderWeeklyBarChart, renderLineChart, renderMeterBars, openModal, closeModal
  } = window.AOS;
  const { openTournamentDetail, renderPasswordPanel } = window.AOSViews.shared;

  function render(root, section, dashboard, user, refresh) {
    if (section === 'training') return renderTraining(root, dashboard, refresh);
    if (section === 'performance') return renderPerformance(root, dashboard, refresh);
    if (section === 'tournaments') return renderTournaments(root, dashboard, refresh);
    if (section === 'profile') return renderProfile(root, dashboard, user, refresh);
    return renderOverview(root, dashboard, user, refresh);
  }

  function renderOverview(root, d, user, refresh) {
    const a = d.analytics;
    const metricSelect = el('select', { 'aria-label': 'Select performance metric' });
    const chartContainer = el('div', {});

    function drawMetric(idx) {
      const series = a.metrics[idx];
      if (!series) {
        chartContainer.replaceChildren(emptyState('Log performance readings to unlock trend charts.'));
        return;
      }
      const deltaText = Number(series.delta) === 0 ? 'No change'
        : `${Number(series.delta) > 0 ? '+' : ''}${fmtNumber(series.delta)} ${series.unit}`;
      chartContainer.replaceChildren(
        el('div', { class: 'metric-chip-grid' },
          el('div', { class: 'metric-chip' }, el('small', { text: 'Latest' }), el('strong', { text: `${fmtNumber(series.latest)} ${series.unit}` })),
          el('div', { class: 'metric-chip' }, el('small', { text: series.lowerIsBetter ? 'Best (Min)' : 'Best (Max)' }), el('strong', { text: `${fmtNumber(series.lowerIsBetter ? series.min : series.max)} ${series.unit}` })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Average' }), el('strong', { text: `${fmtNumber(series.average)} ${series.unit}` })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Recent Δ' }), el('strong', { text: deltaText }))
        ),
        renderLineChart(series)
      );
    }

    a.metrics.forEach((m, i) => metricSelect.append(el('option', { value: i, text: `${m.metricName} (${m.unit})` })));
    metricSelect.addEventListener('change', () => drawMetric(Number(metricSelect.value)));
    drawMetric(0);

    const upcomingSessions = d.training.filter(s => s.status === 'SCHEDULED').slice(0, 5);

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: `${d.profile.sportName} · ${d.profile.experienceLevel}` }),
          el('h1', { class: 'page-title' }, 'Own the ', el('em', { text: 'day.' })),
          el('p', { class: 'page-subtitle', text: `Welcome back, ${user.fullName}. Here is your live performance summary.` })
        )
      ),
      el('div', { class: 'kpi-grid stagger' },
        kpiCard('Total Sessions', fmtNumber(a.totalSessions), `${a.scheduledSessions} scheduled`),
        kpiCard('Completed', fmtNumber(a.completedSessions), `${a.completionRate}% completion rate`),
        kpiCard('Training Volume', `${fmtNumber(a.completedMinutes)}`, 'Completed minutes'),
        kpiCard('Metrics Logged', fmtNumber(d.performance.length), `${a.metrics.length} tracked series`),
        kpiCard('Registrations', fmtNumber(d.registrations.length), `${d.results.length} official result(s)`)
      ),
      el('div', { class: 'grid-charts' },
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: '8-Week Training Load' }),
            el('span', { class: 'panel-note', text: 'Completed minutes per week' })
          ),
          renderWeeklyBarChart(a.weeklyTrend)
        ),
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Minutes by Intensity' }),
            el('span', { class: 'panel-note', text: 'Completed volume' })
          ),
          renderMeterBars(a.minutesByIntensity)
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'Performance Trend Analytics' }),
          a.metrics.length ? metricSelect : null
        ),
        chartContainer
      ),
      el('div', { class: 'grid-2' },
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Upcoming Sessions' }),
            el('span', { class: 'panel-note', text: `${upcomingSessions.length} active` })
          ),
          upcomingSessions.length
            ? buildTable(['Session', 'When', 'Duration', 'Intensity', 'Action'],
                upcomingSessions.map(s => [
                  el('div', {}, el('div', { class: 'cell-primary', text: s.title }), s.coachName ? el('div', { class: 'cell-sub', text: `Coach: ${s.coachName}` }) : null),
                  fmtDateTime(s.sessionDate),
                  `${s.durationMinutes} min`,
                  badge(s.intensity),
                  el('button', {
                    class: 'btn btn-success btn-sm',
                    text: 'Complete',
                    onClick: async () => {
                      try {
                        await api(`/api/athlete/training/${s.id}/complete`, { method: 'POST', body: {} });
                        notify('Session marked complete.', 'success');
                        await refresh();
                      } catch (e) { notify(e.message, 'error'); }
                    }
                  })
                ]))
            : emptyState('No scheduled sessions right now. Head to Training to plan your next session.')
        ),
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Assigned Coaches & Results' })
          ),
          d.coaches.length
            ? el('div', { style: 'margin-bottom:16px' },
                d.coaches.map(c => el('div', { class: 'metric-chip', style: 'margin-bottom:8px' },
                  el('div', { class: 'cell-primary', text: c.fullName }),
                  el('div', { class: 'cell-sub', text: `${c.sportName} · ${c.experienceYears} yrs exp${c.specialization ? ' · ' + c.specialization : ''}` })
                )))
            : emptyState('No coach assigned yet.'),
          d.results.length
            ? el('div', { style: 'margin-top:14px' },
                el('h3', { style: 'margin:0 0 10px', text: 'Latest Tournament Results' }),
                buildTable(['Rank', 'Tournament', 'Score'],
                  d.results.slice(0, 4).map(r => [
                    r.rankingPosition ? rankPill(r.rankingPosition) : '—',
                    r.tournamentName,
                    el('strong', { style: 'color:var(--gold)', text: fmtNumber(r.score) })
                  ])))
            : null
        )
      )
    );
  }

  function openEditSessionModal(s, refresh) {
    const form = el('form', {},
      el('label', {}, 'Session title', el('input', { name: 'title', value: s.title, maxlength: 150, required: true })),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Date & time', el('input', { name: 'sessionDate', type: 'datetime-local', value: toInputDateTime(s.sessionDate), required: true })),
        el('label', {}, 'Duration (minutes)', el('input', { name: 'durationMinutes', type: 'number', min: 1, max: 1440, value: s.durationMinutes, required: true }))
      ),
      el('label', {}, 'Intensity',
        el('select', { name: 'intensity' },
          ['LOW', 'MEDIUM', 'HIGH'].map(lvl => el('option', { value: lvl, text: lvl, selected: s.intensity === lvl }))
        )
      ),
      el('label', {}, 'Description', el('textarea', { name: 'description', maxlength: 1000 }, s.description || '')),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Save changes' })
    );

    bindForm(form, async data => {
      data.durationMinutes = Number(data.durationMinutes);
      await api(`/api/athlete/training/${s.id}`, { method: 'PUT', body: data });
      closeModal();
      notify('Training session updated.', 'success');
      await refresh();
    });

    openModal('Edit Training Session', fmtDateTime(s.sessionDate), form);
  }

  function renderTraining(root, d, refresh) {
    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Session title', el('input', { name: 'title', placeholder: 'e.g., Interval Sprints', maxlength: 150, required: true })),
        el('label', {}, 'Date & time', el('input', { name: 'sessionDate', type: 'datetime-local', required: true }))
      ),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Duration (minutes)', el('input', { name: 'durationMinutes', type: 'number', min: 1, max: 1440, value: 60, required: true })),
        el('label', {}, 'Intensity',
          el('select', { name: 'intensity' },
            ['LOW', 'MEDIUM', 'HIGH'].map(lvl => el('option', { value: lvl, text: lvl, selected: lvl === 'MEDIUM' }))
          )
        )
      ),
      el('label', {}, 'Notes / focus (optional)', el('textarea', { name: 'description', maxlength: 1000, placeholder: 'Warm-up, drills, target pace...' })),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Schedule session' })
    );

    bindForm(form, async (data, f) => {
      data.durationMinutes = Number(data.durationMinutes);
      await api('/api/athlete/training', { method: 'POST', body: data });
      f.reset();
      notify('Training session scheduled.', 'success');
      await refresh();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'TRAINING MANAGEMENT' }),
          el('h1', { class: 'page-title' }, 'Training ', el('em', { text: 'Schedule.' })),
          el('p', { class: 'page-subtitle', text: 'Plan sessions, track intensity, and complete workouts.' })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Schedule New Session' })),
        form
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'All Sessions' }),
          el('span', { class: 'panel-note', text: `${d.training.length} session(s)` })
        ),
        buildTable(['Session', 'Date & Time', 'Duration', 'Intensity', 'Status', 'Actions'],
          d.training.map(s => [
            el('div', {},
              el('div', { class: 'cell-primary', text: s.title }),
              s.description ? el('div', { class: 'cell-sub', text: s.description }) : null,
              s.coachName ? el('div', { class: 'cell-sub', text: `Assigned by Coach ${s.coachName}` }) : null
            ),
            fmtDateTime(s.sessionDate),
            `${s.durationMinutes} min`,
            badge(s.intensity),
            badge(s.status),
            el('div', { class: 'actions-row' },
              s.status === 'SCHEDULED' ? el('button', {
                class: 'btn btn-success btn-sm', text: 'Complete',
                onClick: async () => {
                  try { await api(`/api/athlete/training/${s.id}/complete`, { method: 'POST', body: {} }); notify('Completed!', 'success'); await refresh(); }
                  catch (e) { notify(e.message, 'error'); }
                }
              }) : null,
              s.status === 'SCHEDULED' ? el('button', {
                class: 'btn btn-secondary btn-sm', text: 'Edit',
                onClick: () => openEditSessionModal(s, refresh)
              }) : null,
              s.status === 'SCHEDULED' ? el('button', {
                class: 'btn btn-ghost btn-sm', text: 'Cancel',
                onClick: async () => {
                  try { await api(`/api/athlete/training/${s.id}/cancel`, { method: 'POST', body: {} }); notify('Session cancelled.'); await refresh(); }
                  catch (e) { notify(e.message, 'error'); }
                }
              }) : null,
              el('button', {
                class: 'btn btn-danger btn-sm', text: 'Delete',
                onClick: async () => {
                  try { await api(`/api/athlete/training/${s.id}`, { method: 'DELETE' }); notify('Session removed.'); await refresh(); }
                  catch (e) { notify(e.message, 'error'); }
                }
              })
            )
          ])
        )
      )
    );
  }

  function renderPerformance(root, d, refresh) {
    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Metric name', el('input', { name: 'metricName', placeholder: 'e.g., 100m Sprint, Vertical Jump', maxlength: 100, required: true })),
        el('label', {}, 'Recorded at', el('input', { name: 'recordedAt', type: 'datetime-local', required: true }))
      ),
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Value', el('input', { name: 'metricValue', type: 'number', step: '0.0001', required: true })),
        el('label', {}, 'Unit', el('input', { name: 'unit', placeholder: 'e.g., sec, cm, kg, pts', maxlength: 30, required: true }))
      ),
      el('label', {}, 'Notes (optional)', el('textarea', { name: 'notes', maxlength: 500, placeholder: 'Conditions, equipment, observations...' })),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Log performance metric' })
    );

    bindForm(form, async (data, f) => {
      await api('/api/athlete/performance', { method: 'POST', body: data });
      f.reset();
      notify('Performance record saved.', 'success');
      await refresh();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'PERFORMANCE ANALYTICS' }),
          el('h1', { class: 'page-title' }, 'Performance ', el('em', { text: 'Journal.' })),
          el('p', { class: 'page-subtitle', text: 'Capture objective readings and monitor progression over time.' })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'Log New Metric' })),
        form
      ),
      d.analytics.metrics.length
        ? el('div', { class: 'grid-2' },
            d.analytics.metrics.map(m => el('section', { class: 'panel reveal' },
              el('div', { class: 'panel-head' },
                el('h3', { text: m.metricName }),
                el('span', { class: 'badge badge-gold', text: `${fmtNumber(m.latest)} ${m.unit}` })
              ),
              el('div', { class: 'cell-sub', style: 'margin-bottom:10px', text: `Min: ${fmtNumber(m.min)} · Max: ${fmtNumber(m.max)} · Avg: ${fmtNumber(m.average)} · ${m.count} reading(s)` }),
              renderLineChart(m)
            )))
        : null,
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'Recorded Measurements' }),
          el('span', { class: 'panel-note', text: `${d.performance.length} entry/entries` })
        ),
        buildTable(['Metric', 'Reading', 'Recorded', 'Notes', 'Action'],
          d.performance.map(r => [
            el('span', { class: 'cell-primary', text: r.metricName }),
            el('strong', { style: 'color:var(--gold)', text: `${fmtNumber(r.metricValue)} ${r.unit}` }),
            fmtDateTime(r.recordedAt),
            r.notes || '—',
            el('button', {
              class: 'btn btn-danger btn-sm', text: 'Delete',
              onClick: async () => {
                try { await api(`/api/athlete/performance/${r.id}`, { method: 'DELETE' }); notify('Record deleted.'); await refresh(); }
                catch (e) { notify(e.message, 'error'); }
              }
            })
          ])
        )
      )
    );
  }

  function renderTournaments(root, d, refresh) {
    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'COMPETITIONS' }),
          el('h1', { class: 'page-title' }, 'Tournament ', el('em', { text: 'Calendar.' })),
          el('p', { class: 'page-subtitle', text: `Competing in ${d.profile.sportName}. Register for eligible upcoming events.` })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' },
          el('h2', { text: 'Available & Past Tournaments' }),
          el('span', { class: 'panel-note', text: `${d.tournaments.length} event(s)` })
        ),
        buildTable(['Tournament', 'Sport', 'Dates', 'Capacity', 'Status', 'My Entry', 'Actions'],
          d.tournaments.map(t => {
            const eligible = !t.myRegistrationId
              && t.sportId === d.profile.sportId
              && t.status === 'UPCOMING'
              && t.spotsRemaining > 0;
            const canCancel = t.myRegistrationId
              && (t.myRegistrationStatus === 'PENDING' || t.myRegistrationStatus === 'APPROVED')
              && t.status !== 'COMPLETED';
            return [
              el('div', {},
                el('div', { class: 'cell-primary', text: t.name }),
                t.venue ? el('div', { class: 'cell-sub', text: t.venue }) : null
              ),
              t.sportName,
              el('div', {},
                el('div', { text: `${fmtDate(t.startDate)}` }),
                el('div', { class: 'cell-sub', text: `Deadline: ${fmtDate(t.registrationDeadline)}` })
              ),
              `${t.registeredCount}/${t.maxParticipants}`,
              badge(t.status),
              t.myRegistrationStatus ? badge(t.myRegistrationStatus) : el('span', { class: 'cell-sub', text: '—' }),
              el('div', { class: 'actions-row' },
                el('button', {
                  class: 'btn btn-secondary btn-sm', text: 'Details',
                  onClick: () => openTournamentDetail(t.id)
                }),
                eligible ? el('button', {
                  class: 'btn btn-primary btn-sm', text: 'Register',
                  onClick: async () => {
                    try { await api(`/api/athlete/tournaments/${t.id}/join`, { method: 'POST', body: {} }); notify('Registration submitted.', 'success'); await refresh(); }
                    catch (e) { notify(e.message, 'error'); }
                  }
                }) : null,
                canCancel ? el('button', {
                  class: 'btn btn-danger btn-sm', text: 'Withdraw',
                  onClick: async () => {
                    try { await api(`/api/athlete/registrations/${t.myRegistrationId}/cancel`, { method: 'POST', body: {} }); notify('Registration cancelled.'); await refresh(); }
                    catch (e) { notify(e.message, 'error'); }
                  }
                }) : null
              )
            ];
          })
        )
      ),
      el('section', { class: 'panel reveal' },
        el('div', { class: 'panel-head' }, el('h2', { text: 'My Official Results' })),
        buildTable(['Rank', 'Tournament', 'Score', 'Remarks', 'Recorded'],
          d.results.map(r => [
            r.rankingPosition ? rankPill(r.rankingPosition) : '—',
            el('span', { class: 'cell-primary', text: r.tournamentName }),
            el('strong', { style: 'color:var(--gold)', text: fmtNumber(r.score) }),
            r.remarks || '—',
            fmtDateTime(r.recordedAt)
          ])
        )
      )
    );
  }

  function renderProfile(root, d, user, refresh) {
    const form = el('form', {},
      el('div', { class: 'form-grid-2' },
        el('label', {}, 'Full name', el('input', { value: user.fullName, disabled: true })),
        el('label', {}, 'Sport', el('input', { value: d.profile.sportName, disabled: true }))
      ),
      el('label', {}, 'Experience level',
        el('select', { name: 'experienceLevel' },
          ['BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'PROFESSIONAL'].map(lvl =>
            el('option', { value: lvl, text: lvl, selected: d.profile.experienceLevel === lvl })
          )
        )
      ),
      el('label', {}, 'Athlete bio', el('textarea', { name: 'bio', maxlength: 500, placeholder: 'Goals, discipline, achievements...' }, d.profile.bio || '')),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Save profile' })
    );

    bindForm(form, async data => {
      await api('/api/athlete/profile', { method: 'PUT', body: data });
      notify('Athlete profile updated.', 'success');
      await refresh();
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'PROFILE & SECURITY' }),
          el('h1', { class: 'page-title' }, 'Your ', el('em', { text: 'Identity.' }))
        )
      ),
      el('div', { class: 'grid-2' },
        el('section', { class: 'panel' },
          el('div', { class: 'panel-head' }, el('h2', { text: 'Athlete Profile' })),
          form
        ),
        renderPasswordPanel()
      )
    );
  }

  return { render };
})();
