import { useEffect, useMemo, useState } from 'react';
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { Activity, AlertTriangle, Bell, BusFront, ChevronDown, CircleHelp, LayoutDashboard, LogOut, MapPin, Menu, Navigation, Settings, ShieldCheck, Truck, Wrench, X } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { api, messageOf } from './api/client.js';

const navigation = [
  { to: '/', label: 'Overview', icon: LayoutDashboard },
  { to: '/vehicles', label: 'Vehicles', icon: Truck },
  { to: '/trips', label: 'Trips', icon: BusFront },
  { to: '/maintenance', label: 'Maintenance', icon: Wrench }
];

const numberFields = new Set(['vehicleId', 'progress', 'cost', 'currentMileage', 'odometer', 'nextServiceMileage']);
const chartPalette = ['#5278e8', '#16a67a', '#efa841', '#9ca9be'];

function App() {
  const [authenticated, setAuthenticated] = useState(Boolean(localStorage.getItem('fleet_token')));
  const [menuOpen, setMenuOpen] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const username = localStorage.getItem('fleet_user') || 'Fleet operator';

  function signOut() {
    localStorage.removeItem('fleet_token');
    localStorage.removeItem('fleet_user');
    setAuthenticated(false);
    navigate('/login');
  }

  return (
    <Routes>
      <Route path="/login" element={<AuthPage mode="login" onAuth={() => setAuthenticated(true)} />} />
      <Route path="/register" element={<AuthPage mode="register" onAuth={() => setAuthenticated(true)} />} />
      <Route path="/*" element={
        authenticated ? (
          <div className="shell">
            <aside className={`sidebar${menuOpen ? ' sidebar-open' : ''}`}>
              <div className="brand">
                <div className="brand-mark"><Activity size={21} /></div>
                <span>fleet<span className="brand-light">ops</span><small>OPERATIONS CLOUD</small></span>
              </div>
              <div className="workspace">
                <div className="workspace-icon">LF</div>
                <div><strong>LogiFleet Logistics Group</strong><small>Fleet operations</small></div>
                <ChevronDown size={15} />
              </div>
              <div className="nav-label">WORKSPACE</div>
              <nav>{navigation.map(item => (
                <Link
                  key={item.to}
                  className={location.pathname === item.to ? 'nav-item active' : 'nav-item'}
                  to={item.to}
                  onClick={() => setMenuOpen(false)}
                >
                  <item.icon size={18} />{item.label}
                  {item.to === '/maintenance' && <i className="nav-dot" />}
                </Link>
              ))}</nav>
              <div className="sidebar-bottom">
                <div className="help-card"><CircleHelp size={18} /><div><strong>Need a hand?</strong><small>Fleet operations console</small></div></div>
                <button className="user-card" onClick={() => navigate('/profile')}>
                  <div className="avatar">{username.slice(0, 1).toUpperCase()}</div>
                  <div><strong>{username}</strong><small>Signed-in operator</small></div>
                  <Settings size={16} />
                </button>
              </div>
            </aside>
            <main className="main">
              <header className="topbar">
                <button className="mobile-menu" aria-label="Toggle menu" onClick={() => setMenuOpen(open => !open)}><Menu /></button>
                <div className="crumb">Operations <span>/</span> <b>{navigation.find(item => item.to === location.pathname)?.label || 'Account'}</b></div>
                <div className="top-actions">
                  <span className="live"><i /> Live API data</span>
                  <button className="icon-btn" aria-label="Notifications"><Bell size={19} /></button>
                  <div className="top-profile"><div className="avatar">{username.slice(0, 1).toUpperCase()}</div><span>{username}</span><ChevronDown size={14} /></div>
                </div>
              </header>
              <Routes>
                <Route path="/" element={<Dashboard />} />
                <Route path="/vehicles" element={<ResourcePage kind="vehicles" title="Fleet vehicles" subtitle="Manage vehicle details, availability and assignments." />} />
                <Route path="/trips" element={<ResourcePage kind="trips" title="Trip operations" subtitle="Plan, assign and track fleet trips." />} />
                <Route path="/maintenance" element={<ResourcePage kind="maintenance" title="Maintenance" subtitle="Schedule service and manage repair history." />} />
                <Route path="/profile" element={<Profile user={username} signOut={signOut} />} />
                <Route path="*" element={<NotFound />} />
              </Routes>
            </main>
          </div>
        ) : <Navigate to="/login" replace />
      } />
    </Routes>
  );
}

function AuthPage({ mode, onAuth }) {
  const [form, setForm] = useState({ name: '', email: '', username: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();
  const registering = mode === 'register';

  async function submit(event) {
    event.preventDefault();
    setError('');
    const username = form.username.trim();
    if (username.length < 3 || form.password.length < 8 || (registering && (!form.name.trim() || !form.email.trim()))) {
      setError(registering
        ? 'Enter your name, email, username (at least 3 characters), and password (at least 8 characters).'
        : 'Enter a username (at least 3 characters) and password (at least 8 characters).');
      return;
    }
    setBusy(true);
    try {
      const payload = registering
        ? { name: form.name.trim(), email: form.email.trim(), username, password: form.password }
        : { username, password: form.password };
      const { data } = await api.post(`/auth/${registering ? 'register' : 'login'}`, payload);
      localStorage.setItem('fleet_token', data.token);
      localStorage.setItem('fleet_user', data.username);
      onAuth();
      navigate('/');
    } catch (requestError) {
      setError(messageOf(requestError));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-brand"><div className="brand-mark"><Activity size={21} /></div>fleet<span>ops</span></div>
      <div className="auth-card">
        <div className="auth-icon"><ShieldCheck /></div>
        <div className="eyebrow">LOGIFLEET OPERATIONS</div>
        <h1>{registering ? 'Create your account' : 'Welcome back'}</h1>
        <p>{registering ? 'Register to access fleet operations.' : 'Sign in to your operations workspace.'}</p>
        {error && <div className="alert" role="alert">{error}</div>}
        <form onSubmit={submit}>
          {registering && <>
            <label>Full name
              <input autoComplete="name" value={form.name} onChange={event => setForm({ ...form, name: event.target.value })} required maxLength="100" />
            </label>
            <label>Email address
              <input type="email" autoComplete="email" value={form.email} onChange={event => setForm({ ...form, email: event.target.value })} required maxLength="100" />
            </label>
          </>}
          <label>Username
            <input autoComplete="username" value={form.username} onChange={event => setForm({ ...form, username: event.target.value })} required minLength="3" maxLength="80" />
          </label>
          <label>Password
            <input type="password" autoComplete={registering ? 'new-password' : 'current-password'} value={form.password} onChange={event => setForm({ ...form, password: event.target.value })} required minLength="8" maxLength="128" />
          </label>
          <button className="primary-btn full" disabled={busy}>{busy ? 'Please wait…' : registering ? 'Create account' : 'Sign in'}<span>→</span></button>
        </form>
        <div className="auth-switch">{registering ? 'Already have access?' : 'New to FleetOps?'} <Link to={registering ? '/login' : '/register'}>{registering ? 'Sign in' : 'Create an account'}</Link></div>
      </div>
      <div className="auth-footer">SECURE FLEET OPERATIONS · YOUR DATA STAYS YOURS</div>
    </div>
  );
}

function useLoad(kind) {
  const [state, setState] = useState({ data: [], loading: true, error: '' });

  async function load() {
    setState(current => ({ ...current, loading: true, error: '' }));
    try {
      const { data } = await api.get(`/${kind}`);
      setState({ data: Array.isArray(data) ? data : [], loading: false, error: '' });
    } catch (error) {
      setState({ data: [], loading: false, error: messageOf(error) });
    }
  }

  useEffect(() => { load(); }, [kind]);
  return { ...state, refresh: load };
}

function Dashboard() {
  const vehicles = useLoad('vehicles');
  const trips = useLoad('trips');
  const maintenance = useLoad('maintenance');
  const loading = vehicles.loading || trips.loading || maintenance.loading;
  const errors = [vehicles.error, trips.error, maintenance.error].filter(Boolean);
  const countBy = (items, key) => items.reduce((counts, item) => {
    const status = item[key] || 'Unknown';
    counts[status] = (counts[status] || 0) + 1;
    return counts;
  }, {});
  const availableVehicles = vehicles.data.filter(item => (item.status || '').toLowerCase().includes('avail')).length;
  const activeTrips = trips.data.filter(item => ['active', 'in progress', 'started'].includes((item.status || '').toLowerCase().replace(/[_-]/g, ' '))).length;
  const activeTripRows = trips.data.filter(item => ['active', 'in progress', 'started'].includes((item.status || '').toLowerCase().replace(/[_-]/g, ' ')));
  const openMaintenance = maintenance.data.filter(item => !['complete', 'completed', 'done'].includes((item.status || '').toLowerCase())).length;
  const completedTrips = trips.data.filter(item => ['complete', 'completed', 'done'].includes((item.status || '').toLowerCase())).length;
  const vehicleStatus = Object.entries(countBy(vehicles.data, 'status')).map(([name, value]) => ({ name, value }));
  const tripStatus = Object.entries(countBy(trips.data, 'status')).map(([name, value]) => ({ name, value }));
  const today = new Intl.DateTimeFormat('en', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }).format(new Date()).toUpperCase();
  const stats = [
    ['Total vehicles', vehicles.data.length, 'Across your fleet', <Truck size={19} />],
    ['Available vehicles', availableVehicles, 'Ready for assignment', <ShieldCheck size={19} />],
    ['Vehicles on trip', vehicles.data.filter(item => (item.status || '').toLowerCase().includes('trip')).length, 'Reserved or in operation', <BusFront size={19} />],
    ['Under maintenance', vehicles.data.filter(item => (item.status || '').toLowerCase().includes('maintenance')).length, 'Unavailable for dispatch', <Wrench size={19} />],
    ['Total trips', trips.data.length, 'Across trip history', <Activity size={19} />],
    ['Active trips', activeTrips, 'Currently in progress', <Activity size={19} />],
    ['Completed trips', completedTrips, 'Successfully completed', <ShieldCheck size={19} />],
    ['Pending maintenance', maintenance.data.filter(item => ['scheduled', 'pending'].includes((item.status || '').toLowerCase())).length, 'Awaiting service', <Wrench size={19} />]
  ];

  return (
    <div className="page">
      <div className="page-heading">
        <div><div className="eyebrow">{today} <span className="heading-divider">/</span> LIVE OVERVIEW</div><h1>Good day, {localStorage.getItem('fleet_user') || 'operator'} <span>✦</span></h1><p>Current activity across LogiFleet Logistics Group.</p></div>
        <button className="secondary-btn" onClick={() => { vehicles.refresh(); trips.refresh(); maintenance.refresh(); }}>↻ <span>Refresh data</span></button>
      </div>
      {errors.length > 0 && <div className="alert" role="alert">Some service data could not be loaded: {errors.join(' · ')}</div>}
      <BreakdownPanel activeTrips={activeTripRows} />
      <div className="stat-grid">{stats.map(([label, value, note, icon], index) => (
        <div className="stat-card" key={label}>
          <div className="stat-top"><span>{label}</span><div className={`stat-icon stat-icon-${index}`}>{icon}</div></div>
          <div className="stat-value">{loading ? '—' : value}</div>
          <div className="stat-note"><span className="note-mark">•</span> {note}</div>
        </div>
      ))}</div>
      <div className="chart-grid">
        <section className="panel">
          <div className="panel-head"><div><h2>Vehicle availability</h2><p>Current fleet status breakdown</p></div><span className="panel-badge">{vehicles.data.length} VEHICLES</span></div>
          {vehicles.loading ? <Loading /> : !vehicleStatus.length ? <Empty text="No vehicle records yet." /> : (
            <div className="chart-wrap">
              <ResponsiveContainer width="55%" height={220}><PieChart><Pie data={vehicleStatus} dataKey="value" nameKey="name" innerRadius={56} outerRadius={83} paddingAngle={4}>{vehicleStatus.map((item, index) => <Cell key={item.name} fill={chartPalette[index % chartPalette.length]} />)}</Pie><Tooltip /></PieChart></ResponsiveContainer>
              <div className="legend">{vehicleStatus.map((item, index) => <div key={item.name}><i style={{ background: chartPalette[index % chartPalette.length] }} />{item.name}<b>{item.value}</b></div>)}</div>
            </div>
          )}
        </section>
        <section className="panel">
          <div className="panel-head"><div><h2>Trip activity</h2><p>Trips by current status</p></div><span className="panel-badge">{trips.data.length} TOTAL</span></div>
          {trips.loading ? <Loading /> : !tripStatus.length ? <Empty text="No trip activity yet." /> : (
            <ResponsiveContainer width="100%" height={220}><BarChart data={tripStatus} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}><CartesianGrid strokeDasharray="3 3" vertical={false} /><XAxis dataKey="name" tickLine={false} axisLine={false} /><YAxis allowDecimals={false} tickLine={false} axisLine={false} /><Tooltip /><Bar dataKey="value" fill="#5278e8" radius={[6, 6, 0, 0]} /></BarChart></ResponsiveContainer>
          )}
        </section>
      </div>
      <div className="panel table-panel">
        <div className="panel-head"><div><h2>Recent trips</h2><p>Latest movement across your operations</p></div><Link className="text-link" to="/trips">View all trips →</Link></div>
        <DataTable kind="trips" rows={trips.data.slice(0, 5)} loading={trips.loading} error={trips.error} />
      </div>
      <div className="bottom-grid">
        <div className="panel">
          <div className="panel-head"><div><h2>Maintenance overview</h2><p>Service activity and repair queue</p></div><Link className="text-link" to="/maintenance">View records →</Link></div>
          {maintenance.loading ? <Loading /> : !maintenance.data.length ? <Empty text="No maintenance records yet." /> : (
            <div className="activity-list">{maintenance.data.slice(0, 4).map(item => (
              <div className="activity-row" key={item.id}><div className="activity-icon"><Wrench size={16} /></div><div><strong>{item.maintenanceType || 'Service'} · Vehicle {item.vehicleId || '—'}</strong><small>{item.description || 'Maintenance activity'} · {item.maintenanceDate || ''}</small></div><Status value={item.status} /></div>
            ))}</div>
          )}
        </div>
        <div className="panel quick-panel">
          <div className="panel-head"><div><h2>Fleet snapshot</h2><p>Operational summary from live records</p></div></div>
          <div className="snapshot"><div><span>Completed trips</span><strong>{completedTrips}</strong></div><div><span>Under maintenance</span><strong>{vehicles.data.filter(item => (item.status || '').toLowerCase().includes('maintenance')).length}</strong></div><div><span>Open service records</span><strong>{openMaintenance}</strong></div></div>
        </div>
      </div>
      <footer className="page-footer">LogiFleet Logistics Group <span>•</span> Data loaded from fleet services</footer>
    </div>
  );
}

function BreakdownPanel({ activeTrips }) {
  const [reports, setReports] = useState([]);
  const [points, setPoints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [tripId, setTripId] = useState('');
  const [issueType, setIssueType] = useState('ENGINE_FAILURE');
  const [description, setDescription] = useState('');
  const selectedTrip = activeTrips.find(trip => String(trip.id) === tripId);
  const issueLabels = { ENGINE_FAILURE: 'Engine Failure', TYRE_PUNCTURE: 'Tyre Puncture', OVERHEATING: 'Overheating', BATTERY_PROBLEM: 'Battery Problem', ACCIDENT: 'Accident', OTHER: 'Other' };

  async function load() {
    setLoading(true); setError('');
    try {
      const [reportResult, pointResult] = await Promise.all([api.get('/maintenance/breakdowns'), api.get('/maintenance/service-points')]);
      setReports(Array.isArray(reportResult.data) ? reportResult.data : []);
      setPoints(Array.isArray(pointResult.data) ? pointResult.data : []);
    } catch (requestError) { setError(messageOf(requestError)); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      await api.post('/maintenance/breakdowns', { tripId: Number(tripId), vehicleId: selectedTrip.vehicleId, issueType, description: description.trim() || null });
      setDescription(''); setNotice('Breakdown report saved.'); await load();
    } catch (requestError) { setError(messageOf(requestError)); }
    finally { setBusy(false); }
  }
  return <section className="panel breakdown-panel">
    <div className="panel-head"><div><h2><AlertTriangle size={17} /> Breakdown assistance</h2><p>Report an issue on an active trip and find the nearest registered service point.</p></div><button className="secondary-btn" onClick={load} disabled={loading}>Refresh</button></div>
    {error && <div className="alert" role="alert">{error}</div>}{notice && <div className="success" role="status">{notice}</div>}
    <form className="breakdown-form" onSubmit={submit}>
      <label>Active trip<select required value={tripId} onChange={e => setTripId(e.target.value)}><option value="">Select trip</option>{activeTrips.map(trip => <option key={trip.id} value={trip.id}>Trip {trip.id} · {trip.source} to {trip.destination} · Vehicle {trip.vehicleId}</option>)}</select></label>
      <label>Issue type<select value={issueType} onChange={e => setIssueType(e.target.value)}>{Object.entries(issueLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
      <label className="breakdown-description">Details<input maxLength="1000" value={description} onChange={e => setDescription(e.target.value)} placeholder="Describe the disturbance (optional)" /></label>
      <button className="primary-btn" type="submit" disabled={busy || loading || !selectedTrip}>{busy ? 'Sending report…' : 'Report breakdown'}</button>
    </form>
    <p className="gps-note"><MapPin size={14} /> Vehicle GPS comes from the latest position ingested by a connected tracker. No location is simulated.</p>
    <div className="breakdown-results">
      <div><h3>Registered service points <span>{points.length}</span></h3>{loading ? <Loading /> : points.length === 0 ? <Empty text="No service points are registered yet." /> : <div className="service-point-list">{points.map(point => <div key={point.id}><strong>{point.name}</strong><small>{point.address}</small><small>{(point.services || []).join(', ')}</small><a href={`tel:${point.contactNumber}`}>{point.contactNumber}</a></div>)}</div>}</div>
      <div><h3>Recent breakdown reports <span>{reports.length}</span></h3>{loading ? <Loading /> : reports.length === 0 ? <Empty text="No breakdown reports yet." /> : <div className="breakdown-list">{reports.slice(0, 5).map(report => {
        const direction = report.vehicleLatitude != null && report.servicePointLatitude != null
          ? `https://www.google.com/maps/dir/?api=1&origin=${report.vehicleLatitude},${report.vehicleLongitude}&destination=${report.servicePointLatitude},${report.servicePointLongitude}&travelmode=driving` : null;
        return <article key={report.id}><div className="breakdown-title"><strong>{issueLabels[report.issueType] || report.issueType}</strong><span>Trip {report.tripId} · Vehicle {report.vehicleId}</span></div>
          {report.description && <p>{report.description}</p>}
          {report.recommendationStatus === 'RECOMMENDED' ? <div className="recommendation"><b>{report.servicePointName}</b><span>{report.servicePointAddress}</span><span>{report.distanceKm.toFixed(1)} km · {report.servicePointContact}</span>{direction && <a href={direction} target="_blank" rel="noreferrer"><Navigation size={14} /> Directions</a>}</div>
            : <div className="recommendation-unavailable">{report.recommendationStatus === 'GPS_UNAVAILABLE' ? 'No GPS position is available for this vehicle; report saved without a recommendation.' : 'No active service points are registered; report saved without a recommendation.'}</div>}
          <small>Reported {new Date(report.createdAt).toLocaleString()} · GPS source: {report.gpsSource || 'Unavailable'}</small></article>;
      })}</div>}</div>
    </div>
  </section>;
}

function ResourcePage({ kind, title, subtitle }) {
  const { data, loading, error, refresh } = useLoad(kind);
  const [query, setQuery] = useState('');
  const [record, setRecord] = useState(null);
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const fields = kind === 'vehicles'
    ? [['vehicleNumber', 'Registration number'], ['vehicleType', 'Vehicle type'], ['model', 'Model'], ['driverName', 'Assigned driver'], ['location', 'Location'], ['currentMileage', 'Current mileage']]
    : kind === 'trips'
      ? [['source', 'Source'], ['destination', 'Destination'], ['vehicleId', 'Vehicle'], ['driverName', 'Driver'], ['status', 'Status'], ['startDate', 'Start date'], ['endDate', 'End date'], ['progress', 'Progress (%)']]
      : [['vehicleId', 'Vehicle'], ['maintenanceType', 'Maintenance type'], ['description', 'Description'], ['maintenanceDate', 'Service date'], ['cost', 'Cost'], ['odometer', 'Odometer'], ['nextServiceMileage', 'Next service mileage'], ['status', 'Status']];
  const filtered = useMemo(() => data.filter(item => Object.values(item).some(value => String(value ?? '').toLowerCase().includes(query.toLowerCase()))), [data, query]);
  const actionLabel = kind === 'maintenance' ? 'Schedule service' : kind === 'trips' ? 'Create trip' : 'Add vehicle';

  async function save(value) {
    setBusy(true);
    setNotice('');
    try {
      if (value.id && kind === 'trips') {
        const { data: current } = await api.get(`/trips/${value.id}`);
        const nextStatus = value.status;
        const updated = { ...value };
        delete updated.status;
        await api.put(`/trips/${value.id}`, updated);
        if (nextStatus && nextStatus !== current.status) {
          await api.put(`/trips/${value.id}/status`, { status: nextStatus });
        }
      } else if (value.id) await api.put(`/${kind}/${value.id}`, value);
      else await api.post(`/${kind}`, value);
      setRecord(null);
      setNotice('Changes saved successfully.');
      await refresh();
    } catch (requestError) {
      setNotice(messageOf(requestError));
    } finally {
      setBusy(false);
    }
  }

  async function remove(item) {
    if (!window.confirm(`Delete ${kind === 'vehicles' ? 'vehicle' : kind === 'trips' ? 'trip' : 'maintenance record'} ${item.id}? This cannot be undone.`)) return;
    try {
      await api.delete(`/${kind}/${item.id}`);
      setNotice('Record deleted.');
      await refresh();
    } catch (requestError) {
      setNotice(messageOf(requestError));
    }
  }

  return (
    <div className="page">
      <div className="page-heading"><div><div className="eyebrow">OPERATIONS <span className="heading-divider">/</span> MANAGEMENT</div><h1>{title}</h1><p>{subtitle}</p></div><button className="primary-btn" onClick={() => setRecord({})}>＋ <span>{actionLabel}</span></button></div>
      {notice && <div className={notice === 'Changes saved successfully.' || notice === 'Record deleted.' ? 'success' : 'alert'} role="status">{notice}<button onClick={() => setNotice('')}>×</button></div>}
      {error && <div className="alert" role="alert">{error}</div>}
      <div className="panel resource-panel">
        <div className="resource-toolbar"><div className="searchbox"><span>⌕</span><input aria-label={`Search ${kind}`} placeholder={`Search ${kind}...`} value={query} onChange={event => setQuery(event.target.value)} /></div><div className="toolbar-right"><span>{filtered.length} records</span><button className="secondary-btn" onClick={refresh} aria-label="Refresh records">↻</button></div></div>
        <DataTable kind={kind} rows={filtered} loading={loading} error={error} onEdit={setRecord} onDelete={remove} />
      </div>
      {record && <RecordModal kind={kind} fields={fields} value={record} onClose={() => setRecord(null)} onSave={save} busy={busy} />}
      <footer className="page-footer">LogiFleet Logistics Group <span>•</span> Live records from the API gateway</footer>
    </div>
  );
}

function DataTable({ kind, rows, loading, error, onEdit, onDelete }) {
  const columns = kind === 'vehicles'
    ? [['vehicleNumber', 'Registration'], ['vehicleType', 'Type'], ['model', 'Model'], ['driverName', 'Driver'], ['location', 'Location'], ['currentMileage', 'Mileage'], ['status', 'Status']]
    : kind === 'trips'
      ? [['id', 'Trip'], ['source', 'Route'], ['vehicleId', 'Vehicle'], ['driverName', 'Driver'], ['status', 'Status'], ['progress', 'Progress'], ['startDate', 'Start date']]
      : [['id', 'Record'], ['vehicleId', 'Vehicle'], ['maintenanceType', 'Service type'], ['description', 'Description'], ['maintenanceDate', 'Service date'], ['cost', 'Cost'], ['status', 'Status']];

  if (loading) return <Loading />;
  if (error && !rows.length) return <Empty text="Service data is unavailable." />;
  if (!rows.length) return <Empty text={`No ${kind} found. Add your first record to get started.`} />;

  return (
    <div className="table-scroll"><table><thead><tr>{columns.map(([key, label]) => <th key={key}>{label}</th>)}{(onEdit || onDelete) && <th>Actions</th>}</tr></thead>
      <tbody>{rows.map((row, index) => (
        <tr key={row.id || index}>{columns.map(([key]) => (
          <td key={key}>
            {key === 'status' ? <Status value={row[key]} /> :
              key === 'source' ? <span className="route-cell">{row.source || '—'} <span>→</span> {row.destination || '—'}</span> :
                key === 'progress' ? `${row.progress ?? 0}%` :
                  key === 'cost' && row[key] != null ? `$${Number(row[key]).toLocaleString()}` :
                    row[key] ?? '—'}
          </td>
        ))}{(onEdit || onDelete) && <td className="row-actions">{onEdit && <button onClick={() => onEdit(row)}>Edit</button>}{onDelete && <button className="danger-link" onClick={() => onDelete(row)}>Delete</button>}</td>}</tr>
      ))}</tbody>
    </table></div>
  );
}

function Status({ value }) {
  const normalized = (value || 'unknown').toLowerCase().replaceAll(' ', '-');
  return <span className={`status status-${normalized}`}>{value || 'Unknown'}</span>;
}

function Loading() {
  return <div className="loading"><span className="spinner" /> Loading live data…</div>;
}

function Empty({ text }) {
  return <div className="empty"><div>⌁</div><strong>Nothing to show yet</strong><span>{text}</span></div>;
}

function RecordModal({ kind, fields, value, onClose, onSave, busy }) {
  const [record, setRecord] = useState({ ...value });
  const statusOptions = kind === 'vehicles'
    ? ['Available', 'On Trip', 'Under Maintenance']
    : kind === 'trips'
      ? ['Planned', 'Active', 'Completed', 'Cancelled']
      : ['Scheduled', 'In Progress', 'Completed', 'Pending'];

  function updateField(key, inputValue) {
    const nextValue = numberFields.has(key) && inputValue !== '' ? Number(inputValue) : inputValue;
    setRecord(current => ({ ...current, [key]: nextValue }));
  }

  return (
    <div className="modal-backdrop" onMouseDown={event => event.target === event.currentTarget && onClose()}>
      <form className="modal" onSubmit={event => { event.preventDefault(); onSave(record); }}>
        <div className="modal-head"><div><div className="eyebrow">{value.id ? 'UPDATE RECORD' : 'NEW RECORD'}</div><h2>{value.id ? 'Edit' : 'Create'} {kind === 'vehicles' ? 'vehicle' : kind === 'trips' ? 'trip' : 'maintenance record'}</h2></div><button type="button" className="icon-btn" onClick={onClose} aria-label="Close"><X size={18} /></button></div>
        <div className="form-grid">{fields.map(([key, label]) => (
          <label key={key} className={key === 'description' ? 'span-2' : ''}>{label}
            {key === 'status' ? (
              <select value={record[key] || ''} onChange={event => updateField(key, event.target.value)}><option value="">Select status</option>{statusOptions.map(option => <option key={option}>{option}</option>)}</select>
            ) : key === 'vehicleId' && kind === 'trips' ? (
              <AvailableVehicleSelect value={record[key] ?? ''} onChange={next => updateField(key, next)} />
            ) : (
              <input
                type={kind === 'trips' && (key === 'startDate' || key === 'endDate') ? 'datetime-local' : key.includes('Date') ? 'date' : numberFields.has(key) ? 'number' : 'text'}
                required={['vehicleNumber', 'source', 'destination', 'vehicleId', 'maintenanceType'].includes(key)}
                min={key === 'progress' || key === 'vehicleId' || key === 'currentMileage' || key === 'cost' || key === 'odometer' || key === 'nextServiceMileage' ? '0' : undefined}
                max={key === 'progress' ? '100' : undefined}
                step={key === 'cost' || key === 'currentMileage' || key === 'odometer' || key === 'nextServiceMileage' ? '0.01' : undefined}
                value={kind === 'trips' && (key === 'startDate' || key === 'endDate') && record[key] ? String(record[key]).slice(0, 16) : record[key] ?? ''}
                onChange={event => updateField(key, event.target.value)}
              />
            )}
          </label>
        ))}</div>
        <div className="modal-foot"><button type="button" className="secondary-btn" onClick={onClose}>Cancel</button><button className="primary-btn" disabled={busy}>{busy ? 'Saving…' : 'Save record'}</button></div>
      </form>
    </div>
  );
}

function AvailableVehicleSelect({ value, onChange }) {
  const [vehicles, setVehicles] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/vehicles')
      .then(({ data }) => setVehicles(Array.isArray(data) ? data.filter(vehicle =>
        (vehicle.status || '').toLowerCase().includes('avail') || String(vehicle.id) === String(value)
      ) : []))
      .catch(requestError => setError(messageOf(requestError)));
  }, []);

  return (
    <>
      {error && <small className="field-error">{error}</small>}
      <select required value={value} onChange={event => onChange(event.target.value)}>
        <option value="">Choose an available vehicle</option>
        {vehicles.map(vehicle => <option key={vehicle.id} value={vehicle.id}>{vehicle.vehicleNumber || `Vehicle ${vehicle.id}`} · {vehicle.model || vehicle.vehicleType || 'Fleet vehicle'}</option>)}
      </select>
    </>
  );
}

function Profile({ user, signOut }) {
  return (
    <div className="page">
      <div className="page-heading"><div><div className="eyebrow">ACCOUNT</div><h1>Your profile</h1><p>Signed-in operator information and session controls.</p></div></div>
      <section className="panel profile-panel"><div className="profile-avatar">{user.slice(0, 1).toUpperCase()}</div><div><h2>{user}</h2><p>Authenticated fleet operator</p><span className="status status-available">Active session</span></div><button className="secondary-btn" onClick={signOut}><LogOut size={16} /> Sign out</button></section>
    </div>
  );
}

function NotFound() {
  return <div className="page"><div className="empty"><strong>Page not found</strong><span>The page you requested does not exist.</span><Link className="text-link" to="/">Return to overview</Link></div></div>;
}

export default App;
