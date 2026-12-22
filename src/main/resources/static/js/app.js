'use strict';

(() => {
  const { $, el, api, notify, bindForm } = window.AOS;

  const NAV = {
    athlete: [
      { id: 'overview', label: 'Overview' },
      { id: 'training', label: 'Training Schedule' },
      { id: 'performance', label: 'Performance Analytics' },
      { id: 'tournaments', label: 'Tournaments' },
      { id: 'leaderboards', label: 'Leaderboards' },
      { id: 'profile', label: 'Profile & Security' }
    ],
    coach: [
      { id: 'overview', label: 'Overview' },
      { id: 'athletes', label: 'Athletes & Plans' },
      { id: 'tournaments', label: 'Tournaments & Results' },
      { id: 'leaderboards', label: 'Leaderboards' },
      { id: 'profile', label: 'Profile & Security' }
    ],
    admin: [
      { id: 'overview', label: 'Command Center' },
      { id: 'users', label: 'User Management' },
      { id: 'assignments', label: 'Coach Assignments' },
      { id: 'sports', label: 'Sports Catalog' },
      { id: 'tournaments', label: 'Tournaments' },
      { id: 'leaderboards', label: 'Leaderboards' },
      { id: 'audit', label: 'Audit Logs' },
      { id: 'security', label: 'Account Security' }
    ]
  };

  const state = {
    user: null,
    sports: [],
    roleView: null,
    section: 'overview'
  };

  function primaryRole(user) {
    if (!user || !user.roles) return 'athlete';
    if (user.roles.includes('ROLE_ADMIN')) return 'admin';
    if (user.roles.includes('ROLE_COACH')) return 'coach';
    return 'athlete';
  }

  function closeMobileDrawer() {
    $('sidebar')?.classList.remove('open');
    $('sidebar-overlay')?.classList.remove('open');
    $('menu-toggle')?.setAttribute('aria-expanded', 'false');
  }

  function setAuthMode(mode) {
    const isReg = mode === 'register';
    $('tab-login')?.setAttribute('aria-selected', String(!isReg));
    $('tab-register')?.setAttribute('aria-selected', String(isReg));
    const loginPanel = $('login-panel');
    const regPanel = $('register-panel');
    if (loginPanel) loginPanel.hidden = isReg;
    if (regPanel) regPanel.hidden = !isReg;
  }

  function showAuthView() {
    $('auth-view').hidden = false;
    $('workspace-view').hidden = true;
    const mode = document.body.dataset.authMode || 'login';
    setAuthMode(mode);
  }

  function showWorkspaceView() {
    $('auth-view').hidden = true;
    $('workspace-view').hidden = false;

    const u = state.user;
    $('profile-name').textContent = u.fullName;
    const roleLabel = state.roleView.toUpperCase();
    const sportLabel = u.athlete ? u.athlete.sportName : u.coach ? u.coach.sportName : 'Platform';
    $('profile-meta').textContent = `${roleLabel} · ${sportLabel}`;

    const switcherWrap = $('role-switcher');
    const switcher = $('role-select');
    if (u.roles.includes('ROLE_ADMIN')) {
      switcherWrap.hidden = false;
      switcher.replaceChildren(
        el('option', { value: 'admin', text: 'Admin Console', selected: state.roleView === 'admin' }),
        el('option', { value: 'coach', text: 'Coach View', selected: state.roleView === 'coach' })
      );
      if (u.roles.includes('ROLE_ATHLETE')) {
        switcher.append(el('option', { value: 'athlete', text: 'Athlete View', selected: state.roleView === 'athlete' }));
      }
    } else if (u.roles.includes('ROLE_COACH') && u.roles.includes('ROLE_ATHLETE')) {
      switcherWrap.hidden = false;
      switcher.replaceChildren(
        el('option', { value: 'coach', text: 'Coach View', selected: state.roleView === 'coach' }),
        el('option', { value: 'athlete', text: 'Athlete View', selected: state.roleView === 'athlete' })
      );
    } else {
      switcherWrap.hidden = true;
    }

    renderNav();
  }

  function renderNav() {
    const items = NAV[state.roleView] || NAV.athlete;
    $('nav-list').replaceChildren(
      ...items.map(item =>
        el('button', {
          type: 'button',
          class: 'nav-item',
          'aria-current': state.section === item.id ? 'page' : false,
          onClick: () => {
            state.section = item.id;
            renderNav();
            closeMobileDrawer();
            loadSection().catch(e => notify(e.message, 'error'));
          }
        },
        el('span', { class: 'nav-dot', 'aria-hidden': 'true' }),
        el('span', { text: item.label }))
      )
    );
  }

  async function refreshSports() {
    try {
      state.sports = await api('/api/sports');
      const select = $('register-sports');
      if (select) {
        select.replaceChildren(
          ...state.sports.map(s => el('option', { value: s.id, text: s.name }))
        );
      }
      const sportsCount = $('hero-sports-count');
      if (sportsCount && state.sports.length) {
        sportsCount.textContent = `${state.sports.length} supported sports`;
      }
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  async function loadSection() {
    const root = $('main-content');
    root.setAttribute('aria-busy', 'true');
    try {
      if (state.section === 'leaderboards') {
        await window.AOSViews.shared.renderLeaderboards(root, state.sports);
        return;
      }

      const refresh = async () => {
        await refreshSports();
        await loadSection();
      };

      if (state.roleView === 'athlete') {
        const dash = await api('/api/athlete/dashboard');
        window.AOSViews.athlete.render(root, state.section, dash, state.user, refresh);
      } else if (state.roleView === 'coach') {
        const dash = await api('/api/coach/dashboard');
        window.AOSViews.coach.render(root, state.section, dash, state.user, state.sports, refresh);
      } else if (state.roleView === 'admin') {
        const dash = await api('/api/admin/dashboard');
        await window.AOSViews.admin.render(root, state.section, dash, state.user, state.sports, refresh);
      }
    } finally {
      root.removeAttribute('aria-busy');
    }
  }

  async function enterWorkspace() {
    state.user = await api('/api/auth/me');
    state.roleView = primaryRole(state.user);
    state.section = 'overview';
    showWorkspaceView();
    await loadSection();
  }

  function wireStaticControls() {
    const yearEl = $('year');
    if (yearEl) yearEl.textContent = new Date().getFullYear();

    $('tab-login')?.addEventListener('click', () => setAuthMode('login'));
    $('tab-register')?.addEventListener('click', () => setAuthMode('register'));

    const loginForm = $('login-form');
    if (loginForm) {
      bindForm(loginForm, async (data, f) => {
        await api('/api/auth/login', { method: 'POST', body: data, form: true });
        f.reset();
        await enterWorkspace();
        notify('Welcome back to AthleteOS.', 'success');
      });
    }

    const regForm = $('register-form');
    if (regForm) {
      bindForm(regForm, async (data, f) => {
        data.sportId = Number(data.sportId);
        await api('/api/auth/register', { method: 'POST', body: data });
        f.reset();
        setAuthMode('login');
        notify('Account created. Sign in with your new credentials.', 'success');
      });
    }

    $('role-select')?.addEventListener('change', e => {
      state.roleView = e.target.value;
      state.section = 'overview';
      showWorkspaceView();
      loadSection().catch(err => notify(err.message, 'error'));
    });

    $('logout-btn')?.addEventListener('click', async () => {
      try {
        await api('/api/auth/logout', { method: 'POST', body: {} });
        state.user = null;
        showAuthView();
        notify('Signed out safely.');
      } catch (err) {
        notify(err.message, 'error');
      }
    });

    $('menu-toggle')?.addEventListener('click', () => {
      const open = $('sidebar').classList.toggle('open');
      $('sidebar-overlay').classList.toggle('open', open);
      $('menu-toggle').setAttribute('aria-expanded', String(open));
    });
    $('sidebar-overlay')?.addEventListener('click', closeMobileDrawer);
  }

  async function init() {
    wireStaticControls();
    await refreshSports();
    try {
      await enterWorkspace();
    } catch {
      showAuthView();
    }
  }

  init();
})();
