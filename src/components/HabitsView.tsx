import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import type { Language } from '../types';

type Streak = { count: number; wildcard: boolean };
type HabitStatus = {
  focus: Streak;
  night: Streak;
  walk: Streak;
  supportsNights: boolean;
  usageAccess: boolean;
  nightUnknown: boolean;
  pendingCalendarYear: number | null;
  notifications: boolean;
  vacations: string[];
  stepsAvailable: boolean;
  stepsGranted: boolean;
  stepsToday: number | null;
  stepGoal: number;
};
type HabitBridge = {
  getHabits(language: Language): string;
  setHabitVacation(from: string, to: string, remove: boolean): void;
  requestHabitPermission(permission: 'steps' | 'usage' | 'notifications'): void;
};

const buttonClass = 'min-h-11 border border-current/25 px-3 text-sm disabled:opacity-40';

function HabitCard({ title, description, streak, spanish, children }: {
  title: string;
  description: string;
  streak?: Streak;
  spanish: boolean;
  children?: ReactNode;
}) {
  return (
    <article className="space-y-3 border border-current/20 p-4">
      <div className="flex items-center justify-between gap-3">
        <h2 className="font-semibold">{title}</h2>
        <span className="font-digital text-xl">
          {streak ? (spanish ? `${streak.count} días` : `${streak.count} days`) : '—'}
        </span>
      </div>
      <p className="text-sm opacity-80">{description}</p>
      {streak?.wildcard && <p className="text-sm font-semibold">{spanish ? 'Tienes un comodín' : 'You have a wildcard'}</p>}
      {children}
    </article>
  );
}

export function HabitsView({ language }: { language: Language }) {
  const bridge = (window as Window & { FocusNativeBridge?: HabitBridge }).FocusNativeBridge;
  const [status, setStatus] = useState<HabitStatus | null>(null);
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const spanish = language === 'es';
  const number = new Intl.NumberFormat(spanish ? 'es-ES' : 'en', { useGrouping: true });
  const readStatus = () => {
    const snapshot = bridge?.getHabits?.(language);
    if (snapshot) setStatus(JSON.parse(snapshot));
  };
  useEffect(() => {
    if (!bridge?.getHabits) return;
    readStatus();
    const interval = window.setInterval(readStatus, 1000);
    document.addEventListener('visibilitychange', readStatus);
    return () => {
      window.clearInterval(interval);
      document.removeEventListener('visibilitychange', readStatus);
    };
  }, [bridge, language]);

  const validPeriod = from && to >= from && to >= new Date().toLocaleDateString('sv-SE')
    && !status?.vacations.includes(`${from}/${to}`);
  const addVacation = (event: FormEvent) => {
    event.preventDefault();
    if (!validPeriod) return;
    bridge?.setHabitVacation(from, to, false);
    setFrom('');
    setTo('');
    readStatus();
  };

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-semibold">{spanish ? 'Hábitos' : 'Habits'}</h1>
      <p className="text-sm opacity-80">
        {bridge?.getHabits
          ? spanish ? 'Cada 21 cumplidos consigues un comodín. Cubre un fallo y conserva tu racha.' : 'Every 21 completions earns a wildcard that protects your streak from one miss.'
          : spanish ? 'El seguimiento automático de estos hábitos está disponible en la app de Android.' : 'Automatic tracking for these habits is available in the Android app.'}
      </p>
      {status && !status.notifications && (
        <button type="button" className={buttonClass} onClick={() => bridge?.requestHabitPermission('notifications')}>
          {spanish ? 'Activar avisos de pérdida de racha' : 'Enable streak loss notifications'}
        </button>
      )}
      <HabitCard title={spanish ? 'Focus activo' : 'Focus active'} spanish={spanish} streak={status?.focus}
        description={spanish ? 'Suma un día por cada 24 horas con Focus activo. Desactivarlo rompe la racha o gasta el comodín.' : 'Earn one day for every 24 hours with Focus active. Turning it off breaks the streak or uses the wildcard.'} />
      <HabitCard title={spanish ? 'Buen horario' : 'Good sleep schedule'} spanish={spanish} streak={status?.night}
        description={spanish ? 'De 00:00 a 07:00, usa el móvil un máximo de 5 minutos seguidos. Si te pasas un viernes, sábado o festivo de Madrid capital, conservas tu racha y tu comodín.' : 'From midnight to 7 a.m., use your phone for at most 5 minutes at a time. Your streak and wildcard are protected on Fridays, Saturdays and Madrid city holidays.'}>
        {status?.supportsNights && !status.usageAccess && (
          <button type="button" className={buttonClass} onClick={() => bridge?.requestHabitPermission('usage')}>
            {spanish ? 'Permitir acceso al uso' : 'Allow usage access'}
          </button>
        )}
        {status && !status.supportsNights && <p className="text-sm">{spanish ? 'Requiere Android 9 o posterior.' : 'Requires Android 9 or later.'}</p>}
        {status?.nightUnknown && <p className="text-sm">{spanish ? 'Hay noches sin verificar.' : 'Some nights could not be verified.'}</p>}
        {status?.pendingCalendarYear && (
          <p role="status" className="border border-current/20 p-3 text-sm">
            {spanish ? `Pendiente de verificar los festivos de Madrid de ${status.pendingCalendarYear}. Mientras tanto, conservas tu racha y tu comodín.` : `Waiting for Madrid’s ${status.pendingCalendarYear} holidays. Your streak and wildcard are preserved in the meantime.`}
          </p>
        )}
        {status?.supportsNights && (
          <details className="space-y-3 border-t border-current/15 pt-3">
            <summary className="cursor-pointer text-sm">{spanish ? 'Ajustes avanzados' : 'Advanced settings'}</summary>
            <p className="mt-3 text-sm">{spanish ? 'Vacaciones. Se saltan todas las noches del periodo, incluidas las fechas de inicio y fin.' : 'Vacation. All nights in the period are skipped, including both dates.'}</p>
            <form className="flex flex-wrap items-end gap-2" onSubmit={addVacation}>
              <label className="grid gap-1 text-sm">
                {spanish ? 'Desde' : 'From'}
                <input className="min-h-11 border border-current/25 bg-transparent px-2" type="date" value={from} onChange={(event) => setFrom(event.target.value)} />
              </label>
              <label className="grid gap-1 text-sm">
                {spanish ? 'Hasta' : 'To'}
                <input className="min-h-11 border border-current/25 bg-transparent px-2" type="date" value={to} min={from} onChange={(event) => setTo(event.target.value)} />
              </label>
              <button className={buttonClass} disabled={!validPeriod}>{spanish ? 'Añadir periodo' : 'Add period'}</button>
            </form>
            {status.vacations.map((period) => {
              const [start, end] = period.split('/');
              return (
                <div key={period} className="flex items-center justify-between gap-2 text-sm">
                  <span><time dateTime={start}>{start}</time> – <time dateTime={end}>{end}</time></span>
                  <button type="button" className={buttonClass} onClick={() => {
                    bridge?.setHabitVacation(start, end, true);
                    readStatus();
                  }}>{spanish ? 'Quitar' : 'Remove'}</button>
                </div>
              );
            })}
          </details>
        )}
      </HabitCard>
      <HabitCard title={spanish ? 'Dar una vuelta' : 'Go outside'} spanish={spanish} streak={status?.walk}
        description={spanish ? 'Da 1.500 pasos en el día. Focus los lee de Salud Conectada.' : 'Walk 1,500 steps in a day. Focus reads them from Health Connect.'}>
        {status?.stepsGranted && (
          <p className="text-sm font-medium">
            {status.stepsToday === null
              ? spanish ? 'Aún no hay datos de pasos hoy.' : 'No step data yet today.'
              : `${number.format(status.stepsToday)} / ${number.format(status.stepGoal)} ${spanish ? 'pasos hoy' : 'steps today'}`}
          </p>
        )}
        {status?.stepsAvailable && !status.stepsGranted && (
          <button type="button" className={buttonClass} onClick={() => bridge?.requestHabitPermission('steps')}>
            {spanish ? 'Conectar pasos' : 'Connect steps'}
          </button>
        )}
        {status && !status.stepsAvailable && <p className="text-sm">{spanish ? 'Requiere Salud Conectada en Android 14 o posterior.' : 'Requires Health Connect on Android 14 or later.'}</p>}
      </HabitCard>
    </div>
  );
}
