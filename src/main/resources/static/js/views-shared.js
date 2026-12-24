'use strict';

window.AOSViews = window.AOSViews || {};

window.AOSViews.shared = (() => {
  const { el, api, notify, bindForm, fmtDate, fmtDateTime, fmtNumber, badge, rankPill, buildTable, emptyState, openModal } = window.AOS;

  async function openTournamentDetail(tournamentId) {
    try {
      const detail = await api(`/api/tournaments/${tournamentId}`);
      const t = detail.tournament;
      const body = el('div', { class: 'reveal' },
        el('div', { class: 'metric-chip-grid' },
          el('div', { class: 'metric-chip' }, el('small', { text: 'Sport' }), el('strong', { text: t.sportName })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Status' }), el('div', { style: 'margin-top:4px' }, badge(t.status))),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Capacity' }), el('strong', { text: `${t.registeredCount}/${t.maxParticipants}` })),
          el('div', { class: 'metric-chip' }, el('small', { text: 'Spots left' }), el('strong', { text: t.spotsRemaining }))
        ),
        t.description ? el('p', { class: 'panel-note', style: 'margin:0 0 14px', text: t.description }) : null,
        el('div', { class: 'grid-2', style: 'margin-bottom:18px;gap:10px' },
          el('div', { class: 'cell-sub' }, el('strong', { text: 'Dates: ' }), `${fmtDate(t.startDate)} → ${fmtDate(t.endDate)}`),
          el('div', { class: 'cell-sub' }, el('strong', { text: 'Venue: ' }), t.venue || 'TBA'),
          el('div', { class: 'cell-sub' }, el('strong', { text: 'Registration deadline: ' }), fmtDateTime(t.registrationDeadline)),
          el('div', { class: 'cell-sub' }, el('strong', { text: 'Organizer: ' }), t.createdByName || 'System')
        ),
        el('h3', { style: 'margin:12px 0 10px', text: 'Published Standings' }),
        detail.standings.length
          ? buildTable(['Rank', 'Athlete', 'Score', 'Remarks', 'Recorded'],
              detail.standings.map((r, i) => [
                rankPill(r.rankingPosition || i + 1),
                el('span', { class: 'cell-primary', text: r.athleteName }),
                fmtNumber(r.score),
                r.remarks || '—',
                fmtDateTime(r.recordedAt)
              ]))
          : emptyState('No official results have been published for this tournament yet.')
      );
      openModal(t.name, `${t.sportName} · ${t.venue || 'Venue TBA'}`, body);
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  async function renderLeaderboards(root, sports) {
    const state = { sportId: '', tournamentId: '', metric: '' };
    const content = el('div', {});

    const sportSelect = el('select', { name: 'sportId', 'aria-label': 'Filter by sport' },
      el('option', { value: '', text: 'All sports' }),
      sports.map(s => el('option', { value: s.id, text: s.name }))
    );
    const metricSelect = el('select', { name: 'metric', 'aria-label': 'Filter by performance metric' },
      el('option', { value: '', text: 'Auto-select metric' })
    );

    async function load() {
      const params = new URLSearchParams();
      if (state.sportId) params.set('sportId', state.sportId);
      if (state.metric) params.set('metric', state.metric);
      const data = await api('/api/leaderboards' + (params.toString() ? `?${params}` : ''));

      const currentMetric = state.metric;
      metricSelect.replaceChildren(
        el('option', { value: '', text: 'Auto-select metric' }),
        data.availableMetrics.map(m => el('option', { value: m, text: m, selected: m === currentMetric }))
      );

      content.replaceChildren(
        el('section', { class: 'panel reveal' },
          el('div', { class: 'panel-head' },
            el('h2', { text: 'Tournament Standings' }),
            el('span', { class: 'panel-note', text: `${data.tournamentStandings.length} ranked result(s)` })
          ),
          data.tournamentStandings.length
            ? buildTable(['Rank', 'Athlete', 'Tournament', 'Sport', 'Score', 'Remarks'],
                data.tournamentStandings.map(s => [
                  rankPill(s.rankingPosition || s.rank),
                  el('span', { class: 'cell-primary', text: s.athleteName }),
                  s.tournamentName,
                  s.sportName,
                  el('strong', { style: 'color:var(--gold)', text: fmtNumber(s.score) }),
                  s.remarks || '—'
                ]))
            : emptyState('No tournament results have been posted yet.')
        ),
        el('div', { class: 'grid-2' },
          el('section', { class: 'panel reveal' },
            el('div', { class: 'panel-head' },
              el('h2', { text: 'Top Performers' }),
              el('span', { class: 'panel-note', text: data.topPerformers[0] ? `${data.topPerformers[0].metricName} · ${data.topPerformers[0].lowerIsBetter ? 'Lower' : 'Higher'} is better · rank per sport/unit` : 'Select a metric' })
            ),
            data.topPerformers.length
              ? buildTable(['Rank', 'Athlete', 'Sport', 'Best Reading', 'Recorded'],
                  data.topPerformers.map(p => [
                    rankPill(p.rank),
                    el('span', { class: 'cell-primary', text: p.athleteName }),
                    p.sportName,
                    el('strong', { style: 'color:var(--gold)', text: `${fmtNumber(p.bestValue)} ${p.unit}` }),
                    fmtDate(p.recordedAt)
                  ]))
              : emptyState('No performance metrics logged for this filter yet.')
          ),
          el('section', { class: 'panel reveal' },
            el('div', { class: 'panel-head' },
              el('h2', { text: 'Training Consistency' }),
              el('span', { class: 'panel-note', text: 'Ranked by completed minutes' })
            ),
            data.trainingConsistency.length
              ? buildTable(['Rank', 'Athlete', 'Sport', 'Completed', 'Minutes', 'Rate'],
                  data.trainingConsistency.map(c => [
                    rankPill(c.rank),
                    el('span', { class: 'cell-primary', text: c.athleteName }),
                    c.sportName,
                    `${c.completedSessions}/${c.totalSessions}`,
                    el('strong', { style: 'color:var(--gold)', text: `${fmtNumber(c.completedMinutes)} min` }),
                    `${c.completionRate}%`
                  ]))
              : emptyState('No completed training sessions recorded yet.')
          )
        )
      );
    }

    sportSelect.addEventListener('change', () => {
      state.sportId = sportSelect.value;
      state.metric = '';
      load().catch(e => notify(e.message, 'error'));
    });
    metricSelect.addEventListener('change', () => {
      state.metric = metricSelect.value;
      load().catch(e => notify(e.message, 'error'));
    });

    root.replaceChildren(
      el('div', { class: 'page-header reveal' },
        el('div', {},
          el('p', { class: 'eyebrow', text: 'COMPETITION INTELLIGENCE' }),
          el('h1', { class: 'page-title' }, 'Global ', el('em', { text: 'Leaderboards.' })),
          el('p', { class: 'page-subtitle', text: 'Compare tournament standings, peak metrics, and training consistency across athletes.' })
        )
      ),
      el('div', { class: 'panel' },
        el('div', { class: 'filter-bar' },
          el('label', {}, 'Sport filter', sportSelect),
          el('label', {}, 'Performance metric', metricSelect)
        )
      ),
      content
    );

    await load();
  }

  function renderPasswordPanel() {
    const form = el('form', {},
      el('label', {}, 'Current password',
        el('input', { type: 'password', name: 'currentPassword', required: true, autocomplete: 'current-password' })
      ),
      el('label', {}, 'New password (12–64 characters)',
        el('input', { type: 'password', name: 'newPassword', required: true, minlength: 12, maxlength: 64, autocomplete: 'new-password' })
      ),
      el('button', { type: 'submit', class: 'btn btn-primary', text: 'Update password' })
    );

    bindForm(form, async (data, f) => {
      await api('/api/auth/password', { method: 'PUT', body: data });
      f.reset();
      notify('Password updated successfully.', 'success');
    });

    return el('section', { class: 'panel' },
      el('div', { class: 'panel-head' }, el('h2', { text: 'Account Security' })),
      el('p', { class: 'panel-note', style: 'margin:0 0 14px', text: 'Use a strong passphrase between 12 and 64 characters. All passwords are hashed with bcrypt.' }),
      form
    );
  }

  return { openTournamentDetail, renderLeaderboards, renderPasswordPanel };
})();
