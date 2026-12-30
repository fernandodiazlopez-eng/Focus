import { Language } from './types';

export const TRANSLATIONS: Record<
  Language,
  {
    brand: string;
    tabs: {
      focus: string;
    };
    topBar: {
      settingsLabel: string;
    };
    today: {
      inactiveTitle: string;
      inactiveSubtitle: string;
      activeNormal: string;
      activeStrict: string;
      activateButton: string;
      manageButton: string;
      rulesSummary: string;
      exemptSummary: string;
      usedTodayWord: string;
      availableWord: string;
      pauseLead: string;
      pauseDetail: string;
      pauseDetailMidnight: string;
      exhaustedLead: string;
      exhaustedDetail: string;
      pendingDeactivationBeforeTime: string;
      cancelRequest: string;
      strictPinActiveHint: string;
      appBlockTitle: string;
      appBlockDesc: string;
      appBlockActiveTimer: (mins: number, targetSummary: string) => string;
      appBlockActiveSchedule: (
        start: string,
        end: string,
        targetSummary: string
      ) => string;
      appBlockActivePassword: (targetSummary: string) => string;
      appCountLabel: (count: number) => string;
      websiteCountLabel: (count: number) => string;
      methodTimer: string;
      methodSchedule: string;
      methodPassword: string;
    };
    activateDialog: {
      title: string;
      scrollOptions: string;
      limitedScroll: string;
      limitDetails: string;
      noScrollTitle: string;
      noScrollDesc: string;
      deactivationLabel: string;
      deactivationWait: string;
      deactivationPin: string;
      pinLabel: string;
      pinConfirmLabel: string;
      pinPlaceholder: string;
      pinTooShort: string;
      pinMismatch: string;
      confirmButton: string;
      cancelButton: string;
    };
    manageDialog: {
      title: string;
      currentNormal: string;
      currentStrict: string;
      deactivateIn15Title: string;
      deactivateIn15Desc: string;
      switchToStrictTitle: string;
      switchToStrictDesc: string;
      pendingBeforeTime: string;
      cancelRequest: string;
      backToNormalWithPin: string;
      backToNormalDesc: string;
      deactivateWithPin: string;
      deactivateWithPinDesc: string;
      enterPinPrompt: string;
      pinPlaceholder: string;
      pinInvalid: string;
      confirmPinAction: string;
      backButton: string;
      close: string;
    };
    appBlockDialog: {
      titleTimer: string;
      titleSchedule: string;
      titlePassword: string;
      categoriesLabel: string;
      categoriesHint: string;
      categories: {
        social: string;
        video: string;
        games: string;
        browsers: string;
      };
      deviceAppsLabel: string;
      websitesLabel: string;
      websitesHint: string;
      invalidWebsite: string;
      addWebsiteSuggestion: (domain: string) => string;
      removeWebsite: (domain: string) => string;
      searchOrAddPlaceholder: string;
      addAppButton: string;
      nativeAppsEmptyHint: string;
      durationLabel: string;
      daysLabel: string;
      hoursLabel: string;
      fromLabel: string;
      toLabel: string;
      passwordLabel: string;
      passwordPlaceholder: string;
      passwordHint: string;
      activateBlock: string;
      disableBlock: string;
      close: string;
    };
    settings: {
      title: string;
      advancedTitle: string;
      uninstallTitle: string;
      uninstallDesc: string;
      uninstallPinPrompt: string;
      uninstallPinInvalid: string;
      uninstallConfirm: string;
      uninstallCancel: string;
      languageLabel: string;
      themeLabel: string;
      themeDark: string;
      themeLight: string;
      androidLabel: string;
      androidConnected: string;
      androidPending: string;
      androidPerms: {
        deviceAdmin: { title: string; desc: string };
        accessibility: { title: string; desc: string };
        usageStats: { title: string; desc: string };
        overlay: { title: string; desc: string };
      };
      close: string;
      footerNote: string;
    };
    weekdaysShort: string[];
  }
> = {
  es: {
    brand: 'focus',
    tabs: {
      focus: 'Focus',
    },
    topBar: {
      settingsLabel: 'Ajustes',
    },
    today: {
      inactiveTitle: 'Focus desactivado',
      inactiveSubtitle:
        'Actívalo para limitar el scroll automático en redes compatibles a 30 min al día.',
      activeNormal: 'Focus activo · Espera de 15 min',
      activeStrict: 'Focus activo · Con PIN',
      activateButton: 'Activar Focus',
      manageButton: 'Gestionar Focus',
      rulesSummary:
        '15 min iniciales de scroll · Pausa automática de 2 h · Máximo 30 min diarios',
      exemptSummary:
        'Focus limita los feeds compatibles de Instagram, TikTok y YouTube. Mensajes y búsqueda siguen disponibles.',
      usedTodayWord: 'usados hoy',
      availableWord: 'disponibles en este bloque',
      pauseLead: 'Vuelves a tener 15 min a las',
      pauseDetail: '15 min usados hoy · Pausa automática de 2 h',
      pauseDetailMidnight: 'A medianoche se reinicia el límite diario.',
      exhaustedLead: 'min usados hoy · Disponible mañana',
      exhaustedDetail:
        'Límite diario de 30 min completado. Mensajes y búsqueda siguen disponibles.',
      pendingDeactivationBeforeTime: 'Focus se desactivará a las',
      cancelRequest: 'Cancelar solicitud',
      strictPinActiveHint:
        'Necesitarás tu PIN para desactivar Focus o cambiar el modo.',
      appBlockTitle: 'Bloquear apps y webs',
      appBlockDesc:
        'Bloquea apps y sitios web en navegadores compatibles.',
      appBlockActiveTimer: (mins, targetSummary) =>
        `Activo · Temporizador de ${mins} min · ${targetSummary}`,
      appBlockActiveSchedule: (start, end, targetSummary) =>
        `Activo · Horario ${start}–${end} · ${targetSummary}`,
      appBlockActivePassword: (targetSummary) =>
        `Activo · Con contraseña · ${targetSummary}`,
      appCountLabel: (count) =>
        count === 1 ? '1 app' : `${count} apps`,
      websiteCountLabel: (count) => count === 1 ? '1 web' : `${count} webs`,
      methodTimer: 'Temporizador',
      methodSchedule: 'Horario',
      methodPassword: 'Con contraseña',
    },
    activateDialog: {
      title: 'Elige cómo quieres usar Focus',
      scrollOptions: 'Límite de scroll',
      limitedScroll: 'Hasta 30 minutos de scroll al día',
      limitDetails: 'Dos bloques de 15 minutos, con una pausa de 2 horas entre ellos.',
      noScrollTitle: 'Sin scroll',
      noScrollDesc: 'Bloquea los feeds compatibles desde el primer segundo.',
      deactivationLabel: '¿Cómo quieres desactivar Focus?',
      deactivationWait: 'Esperar 15 minutos',
      deactivationPin: 'Introducir un PIN',
      pinLabel: 'Configurar PIN',
      pinConfirmLabel: 'Confirmar PIN',
      pinPlaceholder: 'Mínimo 4 dígitos',
      pinTooShort: 'El PIN debe tener al menos 4 dígitos.',
      pinMismatch: 'Los PIN no coinciden.',
      confirmButton: 'Activar Focus',
      cancelButton: 'Cancelar',
    },
    manageDialog: {
      title: 'Gestionar Focus',
      currentNormal: '30 min de scroll al día · Espera de 15 min',
      currentStrict: '30 min de scroll al día · Con PIN',
      deactivateIn15Title: 'Desactivar en 15 min',
      deactivateIn15Desc:
        'Focus seguirá activo durante 15 minutos antes de desactivarse.',
      switchToStrictTitle: 'Usar PIN para desactivar',
      switchToStrictDesc:
        'Necesitarás tu PIN para desactivar Focus o cambiar el modo.',
      pendingBeforeTime: 'Focus se desactivará a las',
      cancelRequest: 'Cancelar solicitud',
      backToNormalWithPin: 'Usar la espera de 15 minutos',
      backToNormalDesc: 'Introduce tu PIN para cambiar a 30 minutos de scroll al día con espera para desactivar.',
      deactivateWithPin: 'Desactivar con PIN',
      deactivateWithPinDesc: 'Requiere introducir tu PIN para apagar Focus.',
      enterPinPrompt: 'Introduce tu PIN para confirmar',
      pinPlaceholder: 'PIN',
      pinInvalid: 'El PIN no es correcto.',
      confirmPinAction: 'Confirmar',
      backButton: 'Atrás',
      close: 'Cerrar',
    },
    appBlockDialog: {
      titleTimer: 'Bloquear apps y webs · Temporizador',
      titleSchedule: 'Bloquear apps y webs · Horario',
      titlePassword: 'Bloquear apps y webs · Con contraseña',
      categoriesLabel: 'Bloquear por categoría',
      categoriesHint: 'Aplica a todas las apps de esa categoría en tu dispositivo.',
      categories: {
        social: 'Redes sociales',
        video: 'Vídeo y streaming',
        games: 'Juegos',
        browsers: 'Navegadores',
      },
      deviceAppsLabel: 'Apps del dispositivo',
      websitesLabel: 'Sitios web',
      websitesHint: 'Añade un enlace o dominio. Focus detecta el dominio y sus subdominios en la barra de direcciones de navegadores compatibles.',
      invalidWebsite: 'Introduce un dominio o un enlace web válido.',
      addWebsiteSuggestion: (domain) => `Añadir ${domain}`,
      removeWebsite: (domain) => `Quitar ${domain}`,
      searchOrAddPlaceholder: 'Buscar o escribir nombre de app…',
      addAppButton: 'Añadir',
      nativeAppsEmptyHint:
        'En Android aparecerán aquí automáticamente tus apps instaladas; también puedes añadir una por nombre.',
      durationLabel: 'Duración del bloqueo',
      daysLabel: 'Días activos',
      hoursLabel: 'Franja horaria',
      fromLabel: 'Desde',
      toLabel: 'Hasta',
      passwordLabel: 'Contraseña de desbloqueo',
      passwordPlaceholder: 'Mínimo 4 caracteres',
      passwordHint:
        'La contraseña protege los cambios en este bloqueo de apps y webs.',
      activateBlock: 'Guardar bloqueo',
      disableBlock: 'Desactivar bloqueo',
      close: 'Cerrar',
    },
    settings: {
      title: 'Ajustes',
      advancedTitle: 'Ajustes avanzados',
      uninstallTitle: 'Protección contra desinstalación',
      uninstallDesc:
        'Impide eliminar Focus desde los ajustes de Android mientras el permiso de administrador esté activo.',
      uninstallPinPrompt: 'Introduce tu PIN para desactivar esta protección',
      uninstallPinInvalid: 'El PIN no es correcto.',
      uninstallConfirm: 'Desactivar protección',
      uninstallCancel: 'Cancelar',
      languageLabel: 'Idioma',
      themeLabel: 'Apariencia',
      themeDark: 'Oscuro',
      themeLight: 'Claro',
      androidLabel: 'Permisos del dispositivo (Android)',
      androidConnected: 'Activo',
      androidPending: 'Sin permiso',
      androidPerms: {
        deviceAdmin: {
          title: 'Administrador del dispositivo',
          desc: 'Bloquea la desinstalación de la app desde los ajustes del sistema.',
        },
        accessibility: {
          title: 'Servicio de Accesibilidad',
          desc: 'Detecta y limita el feed infinito manteniendo mensajes y búsqueda.',
        },
        usageStats: {
          title: 'Acceso a datos de uso',
          desc: 'Mide el tiempo real de scroll en redes compatibles.',
        },
        overlay: {
          title: 'Mostrar sobre otras apps',
          desc: 'Aplica los bloqueos activos en pantalla.',
        },
      },
      close: 'Cerrar',
      footerNote: 'Reinicio diario automático a medianoche (hora local)',
    },
    weekdaysShort: ['L', 'M', 'X', 'J', 'V', 'S', 'D'],
  },
  en: {
    brand: 'focus',
    tabs: {
      focus: 'Focus',
    },
    topBar: {
      settingsLabel: 'Settings',
    },
    today: {
      inactiveTitle: 'Focus is off',
      inactiveSubtitle:
        'Turn it on to limit infinite feed scrolling on compatible networks to 30 min a day.',
      activeNormal: 'Focus active · 15 min wait',
      activeStrict: 'Focus active · PIN',
      activateButton: 'Activate Focus',
      manageButton: 'Manage Focus',
      rulesSummary:
        '15 min initial scroll · Automatic 2 h pause · 30 min daily maximum',
      exemptSummary:
        'Focus limits supported feeds in Instagram, TikTok and YouTube. Messages and search stay available.',
      usedTodayWord: 'used today',
      availableWord: 'available in this window',
      pauseLead: '15 min available again at',
      pauseDetail: '15 min used today · Automatic 2 h pause',
      pauseDetailMidnight: 'Your daily limit resets at midnight.',
      exhaustedLead: 'min used today · Available tomorrow',
      exhaustedDetail:
        'Daily 30 min limit reached. Messages and search remain available.',
      pendingDeactivationBeforeTime: 'Focus will turn off at',
      cancelRequest: 'Cancel request',
      strictPinActiveHint:
        'You will need your PIN to turn off Focus or change modes.',
      appBlockTitle: 'Block apps and websites',
      appBlockDesc:
        'Block apps and websites in supported browsers.',
      appBlockActiveTimer: (mins, targetSummary) =>
        `Active · ${mins} min timer · ${targetSummary}`,
      appBlockActiveSchedule: (start, end, targetSummary) =>
        `Active · Schedule ${start}–${end} · ${targetSummary}`,
      appBlockActivePassword: (targetSummary) =>
        `Active · Password lock · ${targetSummary}`,
      appCountLabel: (count) =>
        count === 1 ? '1 app' : `${count} apps`,
      websiteCountLabel: (count) => count === 1 ? '1 website' : `${count} websites`,
      methodTimer: 'Timer',
      methodSchedule: 'Schedule',
      methodPassword: 'With password',
    },
    activateDialog: {
      title: 'Choose how to use Focus',
      scrollOptions: 'Scroll limit',
      limitedScroll: 'Up to 30 minutes of scroll per day',
      limitDetails: 'Two 15-minute windows with a 2-hour break between them.',
      noScrollTitle: 'No scroll',
      noScrollDesc: 'Blocks supported feeds immediately.',
      deactivationLabel: 'How do you want to turn off Focus?',
      deactivationWait: 'Wait 15 minutes',
      deactivationPin: 'Enter a PIN',
      pinLabel: 'Set PIN',
      pinConfirmLabel: 'Confirm PIN',
      pinPlaceholder: 'At least 4 digits',
      pinTooShort: 'PIN must be at least 4 characters.',
      pinMismatch: 'PINs do not match.',
      confirmButton: 'Activate Focus',
      cancelButton: 'Cancel',
    },
    manageDialog: {
      title: 'Manage Focus',
      currentNormal: '30 min of scroll per day · 15 min wait',
      currentStrict: '30 min of scroll per day · PIN',
      deactivateIn15Title: 'Turn off in 15 min',
      deactivateIn15Desc: 'Focus stays active for 15 minutes before turning off.',
      switchToStrictTitle: 'Use a PIN to turn off Focus',
      switchToStrictDesc:
        'You will need your PIN to turn off Focus or change modes.',
      pendingBeforeTime: 'Focus will turn off at',
      cancelRequest: 'Cancel request',
      backToNormalWithPin: 'Use the 15-minute wait',
      backToNormalDesc: 'Enter your PIN to switch to 30 minutes of scroll per day with a wait to turn off Focus.',
      deactivateWithPin: 'Turn off with PIN',
      deactivateWithPinDesc: 'Requires entering your PIN to turn off Focus.',
      enterPinPrompt: 'Enter your PIN to confirm',
      pinPlaceholder: 'PIN',
      pinInvalid: 'Incorrect PIN.',
      confirmPinAction: 'Confirm',
      backButton: 'Back',
      close: 'Close',
    },
    appBlockDialog: {
      titleTimer: 'Block apps and websites · Timer',
      titleSchedule: 'Block apps and websites · Schedule',
      titlePassword: 'Block apps and websites · With password',
      categoriesLabel: 'Block by category',
      categoriesHint: 'Applies to all apps in that category on your device.',
      categories: {
        social: 'Social media',
        video: 'Video & streaming',
        games: 'Games',
        browsers: 'Browsers',
      },
      deviceAppsLabel: 'Device apps',
      websitesLabel: 'Websites',
      websitesHint: 'Add a link or domain. Focus detects the domain and its subdomains in the address bar of supported browsers.',
      invalidWebsite: 'Enter a valid domain or web link.',
      addWebsiteSuggestion: (domain) => `Add ${domain}`,
      removeWebsite: (domain) => `Remove ${domain}`,
      searchOrAddPlaceholder: 'Search or type an app name…',
      addAppButton: 'Add',
      nativeAppsEmptyHint:
        'On Android your installed apps appear here automatically; you can also add one by name.',
      durationLabel: 'Block duration',
      daysLabel: 'Active days',
      hoursLabel: 'Time window',
      fromLabel: 'From',
      toLabel: 'To',
      passwordLabel: 'Unlock password',
      passwordPlaceholder: 'At least 4 characters',
      passwordHint:
        'The password protects changes to this app and website block.',
      activateBlock: 'Save block',
      disableBlock: 'Turn off block',
      close: 'Close',
    },
    settings: {
      title: 'Settings',
      advancedTitle: 'Advanced settings',
      uninstallTitle: 'Uninstall protection',
      uninstallDesc:
        'Prevents removing Focus from Android settings while Device Admin permission is active.',
      uninstallPinPrompt: 'Enter your PIN to turn off uninstall protection',
      uninstallPinInvalid: 'Incorrect PIN.',
      uninstallConfirm: 'Disable protection',
      uninstallCancel: 'Cancel',
      languageLabel: 'Language',
      themeLabel: 'Appearance',
      themeDark: 'Dark',
      themeLight: 'Light',
      androidLabel: 'Device permissions (Android)',
      androidConnected: 'Active',
      androidPending: 'Not granted',
      androidPerms: {
        deviceAdmin: {
          title: 'Device Administrator',
          desc: 'Blocks app uninstallation from Android system settings.',
        },
        accessibility: {
          title: 'Accessibility Service',
          desc: 'Detects and limits infinite feeds while keeping messages and search available.',
        },
        usageStats: {
          title: 'Usage Access',
          desc: 'Measures real scroll time across compatible networks.',
        },
        overlay: {
          title: 'Display over other apps',
          desc: 'Applies active locks on screen.',
        },
      },
      close: 'Close',
      footerNote: 'Resets daily at local midnight',
    },
    weekdaysShort: ['M', 'T', 'W', 'T', 'F', 'S', 'S'],
  },
};
