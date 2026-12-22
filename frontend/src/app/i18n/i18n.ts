import {
  Injectable,
  LOCALE_ID,
  Pipe,
  PipeTransform,
  Provider,
  signal
} from '@angular/core';

import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import localeAr from '@angular/common/locales/ar';
import localeEs from '@angular/common/locales/es';

import { es } from './es';
import { ar } from './ar';
import { Dictionary, TranslationKey, en } from './en';
import { fr } from './fr';

export type Lang = 'en' | 'fr' | 'ar' | 'es';

export const LANGS: {
  code: Lang;
  label: string;
  dir: 'ltr' | 'rtl';
}[] = [
  { code: 'en', label: 'English', dir: 'ltr' },
  { code: 'fr', label: 'Français', dir: 'ltr' },
  { code: 'ar', label: 'العربية', dir: 'rtl' },
  { code: 'es', label: 'Español', dir: 'ltr' },
];

const DICTS: Record<Lang, Dictionary> = {
  en,
  fr,
  ar,
  es
};

const STORAGE_KEY = 'sf-lang';

export let currentLang: Lang = detectLang();

const activeLanguage = signal<Lang>(currentLang);

function detectLang(): Lang {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);

    if (
      saved === 'en' ||
      saved === 'fr' ||
      saved === 'ar' ||
      saved === 'es'
    ) {
      return saved;
    }
  } catch {
    // Storage unavailable
  }

  const nav = (
    typeof navigator !== 'undefined'
      ? navigator.language
      : 'en'
  ).slice(0, 2);

  return nav === 'fr' || nav === 'ar' || nav === 'es'
    ? nav
    : 'en';
}

export function translate(
  key: TranslationKey,
  params?: Record<string, string | number>
): string {
  let text =
    DICTS[activeLanguage()][key] ??
    en[key] ??
    key;

  if (params) {
    for (const [k, v] of Object.entries(params)) {
      text = text.replaceAll(`{${k}}`, String(v));
    }
  }

  return text;
}

export function applyDocumentLanguage(): void {
  const meta = LANGS.find(
    (l) => l.code === currentLang
  )!;

  document.documentElement.lang = currentLang;
  document.documentElement.dir = meta.dir;
}

export function provideI18n(): Provider[] {
  registerLocaleData(localeFr);
  registerLocaleData(localeAr);
  registerLocaleData(localeEs);

  return [
    {
      provide: LOCALE_ID,
      useValue: currentLang === 'en'
        ? 'en-US'
        : currentLang
    }
  ];
}

@Injectable({
  providedIn: 'root'
})
export class I18nService {

  get lang(): Lang {
    return activeLanguage();
  }

  get dir(): 'ltr' | 'rtl' {
    return this.lang === 'ar' ? 'rtl' : 'ltr';
  }

  readonly languages = LANGS;

  private request = 0;

  t(
    key: TranslationKey,
    params?: Record<string, string | number>
  ): string {
    return translate(key, params);
  }

  setLanguage(lang: Lang): void {

    if (!LANGS.some(item => item.code === lang)) {
      return;
    }

    const id = ++this.request;

    if (lang === currentLang) {
      return;
    }

    const update = () => {

      if (id !== this.request) {
        return;
      }

      currentLang = lang;

      activeLanguage.set(lang);

      applyDocumentLanguage();

      try {
        localStorage.setItem(STORAGE_KEY, lang);
      } catch {
        // Storage unavailable
      }
    };

    if (
      typeof document.startViewTransition === 'function'
      && !window.matchMedia(
        '(prefers-reduced-motion: reduce)'
      ).matches
    ) {
      document.startViewTransition(update);
    } else {
      update();
    }
  }
}

@Pipe({
  name: 't',
  pure: false
})
export class TranslatePipe implements PipeTransform {

  transform(
    key: TranslationKey,
    params?: Record<string, string | number>
  ): string {
    return translate(key, params);
  }
}

@Pipe({
  name: 'td',
  pure: false
})
export class TranslateDynamicPipe implements PipeTransform {

  transform(
    key: string,
    params?: Record<string, string | number>
  ): string {
    return key in en
      ? translate(key as TranslationKey, params)
      : key;
  }
}
const localizedText: Record<string,string[]> = {"SUMMER":["Stage d’été","Prácticas de verano","تدريب صيفي"],"INITIATION":["Stage d’initiation","Prácticas de iniciación","تدريب استكشافي"],"Personal":["Identité","Datos personales","المعلومات الشخصية"],"Education":["Formation","Formación","التكوين"],"Skills":["Compétences","Competencias","المهارات"],"Preferences":["Préférences","Preferencias","التفضيلات"],"Resume":["CV","CV","السيرة الذاتية"],"Done":["Terminé","Fin","تم"],"No resume attached":["Aucun CV joint","Sin CV adjunto","لم ترفق سيرة ذاتية"],"Profile":["Profil","Perfil","الملف الشخصي"],"Review":["Vérification","Revisión","المراجعة"],"Cover letter":["Lettre de motivation","Carta de presentación","رسالة التحفيز"],"Save & continue":["Enregistrer et continuer","Guardar y continuar","حفظ ومتابعة"],"Saving…":["Enregistrement…","Guardando…","جارٍ الحفظ…"],"Sending…":["Envoi…","Enviando…","جارٍ الإرسال…"],"Submit application":["Envoyer ma candidature","Enviar candidatura","إرسال الطلب"],"Uploading…":["Téléversement…","Subiendo…","جارٍ الرفع…"],"Drop a PDF here or click to browse":["Déposez un CV en PDF ou cliquez pour le choisir","Arrastra un PDF o haz clic para seleccionarlo","اسحب ملف PDF هنا أو انقر لاختياره"],"Upload a new PDF (max 5 MB)":["Ajouter un PDF (5 Mo max.)","Subir un PDF (máx. 5 MB)","رفع ملف PDF (حتى 5 ميغابايت)"],"Tell us about you":["Présentez-vous","Háblanos de ti","عرّف بنفسك"],"Your education":["Votre formation","Tu formación","تكوينك"],"Your skills":["Vos compétences","Tus competencias","مهاراتك"],"What are you looking for?":["Quel stage recherchez-vous ?","¿Qué prácticas buscas?","ما نوع التدريب الذي تبحث عنه؟"],"Resume & links":["CV et liens professionnels","CV y enlaces","السيرة الذاتية والروابط"],"All set!":["Votre profil est prêt !","¡Todo listo!","ملفك جاهز!"],"Your name, city and a one-line headline recruiters will read first.":["Indiquez votre nom, votre ville et le titre que les recruteurs verront en premier.","Indica tu nombre, ciudad y un título breve.","أدخل اسمك ومدينتك وعنوانًا موجزًا لملفك."],"School, program, current level and field of specialization.":["Précisez votre établissement, votre cursus, votre niveau et votre spécialité.","Indica tu centro, programa, nivel y especialidad.","حدّد مؤسستك ومسارك ومستواك وتخصصك."],"Add technical and soft skills with an honest level — it drives Smart Match.":["Évaluez vos compétences techniques et relationnelles pour affiner vos recommandations.","Indica tu nivel en cada competencia para mejorar las recomendaciones.","حدّد مستواك في كل مهارة لتحسين التوصيات."],"Work mode, internship type, cities and availability.":["Choisissez le type de stage, le mode de travail, les villes et votre disponibilité.","Elige modalidad, tipo de prácticas, ciudades y disponibilidad.","اختر نوع التدريب ونمط العمل والمدن وتاريخ التفرغ."],"Upload a PDF resume and add your LinkedIn / GitHub.":["Ajoutez votre CV en PDF et vos liens LinkedIn et GitHub.","Sube tu CV en PDF y añade tus enlaces de LinkedIn y GitHub.","أضف سيرتك الذاتية بصيغة PDF وروابط LinkedIn وGitHub."],"Your career workspace is ready.":["Vous pouvez maintenant explorer les offres.","Ya puedes explorar las ofertas.","يمكنك الآن تصفح العروض."],"Software Engineering":["Génie logiciel","Ingeniería de software","هندسة البرمجيات"],"Web Development":["Développement web","Desarrollo web","تطوير الويب"],"Data Science & AI":["Science des données et IA","Ciencia de datos e IA","علم البيانات والذكاء الاصطناعي"],"Cybersecurity":["Cybersécurité","Ciberseguridad","الأمن السيبراني"],"Mobile Development":["Développement mobile","Desarrollo móvil","تطوير تطبيقات الهاتف"],"Embedded Systems":["Systèmes embarqués","Sistemas embebidos","الأنظمة المدمجة"],"Business & Marketing":["Commerce et marketing","Negocios y marketing","الأعمال والتسويق"],"Finance & Consulting":["Finance et conseil","Finanzas y consultoría","المالية والاستشارات"],"Cloud & DevOps":["Cloud et DevOps","Nube y DevOps","الحوسبة السحابية وDevOps"],"UI/UX Design":["Design UX/UI","Diseño UX/UI","تصميم الواجهات وتجربة المستخدم"],"You know ":["Vous maîtrisez ","Dominas ","تتقن "],"Same field: ":["Même domaine : ","Mismo campo: ","نفس التخصص: "],"Offer is in ":["Domaine du stage : ","Área de la oferta: ","مجال التدريب: "],"Your profile talks about ":["Votre profil mentionne ","Tu perfil incluye ","يتضمن ملفك "],"Level requirement met.":["Niveau requis atteint.","Cumples el nivel requerido.","تستوفي المستوى المطلوب."],"Open to all levels.":["Tous niveaux acceptés.","Todos los niveles.","جميع المستويات مقبولة."],"Fully remote.":["Entièrement à distance.","En remoto.","عن بُعد بالكامل."],"Available on time.":["Disponible à la date prévue.","Disponible a tiempo.","متاح في الموعد."],"Available after the expected start date.":["Disponibilité après le début du stage.","Disponibilidad posterior al inicio.","التفرغ بعد بداية التدريب."],"Add your availability date.":["Indiquez votre disponibilité.","Indica tu disponibilidad.","حدّد تاريخ التفرغ."],"Add your study level.":["Indiquez votre niveau d’études.","Indica tu nivel de estudios.","حدّد مستواك الدراسي."],"Set your field of specialization.":["Précisez votre spécialité.","Indica tu especialidad.","حدّد تخصصك."]," fits your preference.":[" correspond à votre préférence."," coincide con tus preferencias."," يوافق تفضيلاتك."]," is in your preferred locations.":[" fait partie de vos villes préférées."," está entre tus ciudades favoritas."," ضمن مدنك المفضلة."]};
Object.assign(localizedText, {
  "Save changes": [
    "Enregistrer les modifications",
    "Guardar cambios",
    "حفظ التغييرات"
  ],
  "Add a headline": [
    "Ajouter un intitulé",
    "Añadir un titular",
    "إضافة عنوان"
  ],
  "Add your school and degree": [
    "Indiquer votre établissement et votre diplôme",
    "Indicar centro y título",
    "إضافة المؤسسة والشهادة"
  ],
  "Set your study level": [
    "Préciser votre niveau d’études",
    "Indicar nivel de estudios",
    "تحديد المستوى الدراسي"
  ],
  "Choose your field": [
    "Choisir votre domaine",
    "Elegir especialidad",
    "اختيار التخصص"
  ],
  "Add at least 5 skills": [
    "Ajouter au moins 5 compétences",
    "Añadir al menos 5 competencias",
    "إضافة 5 مهارات على الأقل"
  ],
  "Set internship preferences": [
    "Préciser vos préférences de stage",
    "Indicar preferencias de prácticas",
    "تحديد تفضيلات التدريب"
  ],
  "Set your availability": [
    "Indiquer vos disponibilités",
    "Indicar disponibilidad",
    "تحديد موعد التفرغ"
  ],
  "Upload a PDF resume": [
    "Ajouter un CV au format PDF",
    "Subir un CV en PDF",
    "رفع سيرة ذاتية بصيغة PDF"
  ],
  "Add LinkedIn or GitHub": [
    "Ajouter un lien LinkedIn ou GitHub",
    "Añadir LinkedIn o GitHub",
    "إضافة رابط LinkedIn أو GitHub"
  ],
  "Write a short bio": [
    "Rédiger une courte biographie",
    "Escribir una breve biografía",
    "كتابة نبذة قصيرة"
  ],
  "Edit offer": [
    "Modifier l’offre",
    "Editar oferta",
    "تعديل العرض"
  ],
  "New internship offer": [
    "Nouvelle offre de stage",
    "Nueva oferta de prácticas",
    "عرض تدريب جديد"
  ],
  "Basics": [
    "Informations générales",
    "Datos básicos",
    "معلومات أساسية"
  ],
  "Description": [
    "Description",
    "Descripción",
    "الوصف"
  ],
  "Skills & level": [
    "Compétences et niveau",
    "Competencias y nivel",
    "المهارات والمستوى"
  ],
  "Conditions": [
    "Conditions",
    "Condiciones",
    "الشروط"
  ],
  "Preview": [
    "Aperçu",
    "Vista previa",
    "معاينة"
  ],
  "Save draft": [
    "Enregistrer le brouillon",
    "Guardar borrador",
    "حفظ المسودة"
  ],
  "Unpaid": [
    "Non rémunéré",
    "Sin remuneración",
    "غير مؤدى عنه"
  ],
  "MAD/month": [
    "MAD/mois",
    "MAD/mes",
    "درهم شهريًا"
  ],
  "Match": [
    "Compatibilité",
    "Compatibilidad",
    "التوافق"
  ],
  "Timeline": [
    "Historique",
    "Historial",
    "السجل"
  ],
  "Notes": [
    "Notes",
    "Notas",
    "ملاحظات"
  ],
  "Propose new slot": [
    "Proposer un autre créneau",
    "Proponer otro horario",
    "اقتراح موعد آخر"
  ],
  "Edit": [
    "Modifier",
    "Editar",
    "تعديل"
  ],
  "online": [
    "En ligne",
    "En línea",
    "عن بُعد"
  ],
  "phone": [
    "Par téléphone",
    "Por teléfono",
    "عبر الهاتف"
  ],
  "on_site": [
    "Sur place",
    "Presencial",
    "حضوري"
  ],
  "onsite": [
    "Sur place",
    "Presencial",
    "حضوري"
  ],
  "in_person": [
    "Sur place",
    "Presencial",
    "حضوري"
  ],
  "Application submitted": [
    "Candidature envoyée",
    "Candidatura enviada",
    "تم إرسال الطلب"
  ],
  "by": [
    "par",
    "por",
    "بواسطة"
  ],
  "Interview": [
    "Entretien",
    "Entrevista",
    "مقابلة"
  ],
  "Online": [
    "En ligne",
    "En línea",
    "عن بُعد"
  ],
  "Phone": [
    "Par téléphone",
    "Por teléfono",
    "عبر الهاتف"
  ],
  "On-site": [
    "Sur place",
    "Presencial",
    "حضوري"
  ]
});
export const displayLanguage = activeLanguage.asReadonly();
@Pipe({name:'sfText',pure:false})
export class SfTextPipe implements PipeTransform {
 transform(value: string | null | undefined): string {
  const lang=activeLanguage(), s=value ?? '';
  const demo=/^Stage (PFE|PFA|SUMMER|INITIATION) à (.+?) pour (.+?)\. Offre fictive publiée par Manar\.$/.exec(s);
  if(demo && lang!=='fr'){
    const a=lang==='es'?1:lang==='ar'?2:0;
    const kind=demo[1]==='SUMMER'?['Summer internship','Prácticas de verano','تدريب صيفي'][a]:demo[1]==='INITIATION'?['Introductory internship','Prácticas de iniciación','تدريب استكشافي'][a]:demo[1];
    const tasks:Record<string,string[]>={
    'concevoir des formulaires accessibles et des écrans adaptatifs':['Design accessible forms and responsive screens','Diseñar formularios accesibles e interfaces adaptables','تصميم نماذج ميسّرة وواجهات متجاوبة'],
    'créer des API REST et tester les règles métier':['Build REST APIs and test business rules','Crear API REST y probar reglas de negocio','تطوير واجهات REST واختبار قواعد العمل'],
    'nettoyer les données et construire un tableau de bord':['Clean data and build a dashboard','Depurar datos y crear un panel','تنظيف البيانات وإنشاء لوحة معلومات'],
    'mener des entretiens et tester un prototype interactif':['Interview users and test a prototype','Entrevistar a usuarios y probar un prototipo','إجراء مقابلات واختبار نموذج تفاعلي'],
    'automatiser les déploiements et documenter le suivi des services':['Automate deployments and document monitoring','Automatizar despliegues y documentar la supervisión','أتمتة النشر وتوثيق مراقبة الخدمات'],
    'développer un parcours mobile utilisable hors connexion':['Build an offline mobile experience','Crear una experiencia móvil sin conexión','تطوير تجربة هاتف تعمل دون اتصال'],
    'mesurer les conversions et comparer les campagnes':['Measure conversions and compare campaigns','Medir conversiones y comparar campañas','قياس التحويلات ومقارنة الحملات'],
    'analyser les écarts budgétaires et préparer des prévisions':['Analyse budget variances and prepare forecasts','Analizar desviaciones y elaborar previsiones','تحليل فروق الميزانية وإعداد التوقعات'],
    'intégrer des capteurs et mesurer la consommation du prototype':['Integrate sensors and measure energy use','Integrar sensores y medir el consumo','دمج المستشعرات وقياس استهلاك الطاقة'],
    'documenter les droits des équipes et préparer une revue des accès':['Document permissions and prepare an access review','Documentar permisos y preparar una revisión de accesos','توثيق الصلاحيات والتحضير لمراجعة الوصول']};
    const task=tasks[demo[3]]?.[a];
    if(task) return [kind,demo[2],task,['Demo by Manar','Simulación de Manar','عرض تجريبي من منار'][a]].join(' · ');
  }
  if(lang==='en') return s==='SUMMER'?'Summer internship':s==='INITIATION'?'Introductory internship':s;
  const i=lang==='fr'?0:lang==='es'?1:2;
  const tr=(k:string)=>localizedText[k]?.[i] ?? k;
  if(localizedText[s]) return tr(s);
  for(const p of ['You know ','Same field: ','Offer is in ','Your profile talks about ']) if(s.startsWith(p)) return tr(p)+tr(s.slice(p.length));
  for(const p of [' fits your preference.',' is in your preferred locations.']) if(s.endsWith(p)) return tr(s.slice(0,-p.length))+tr(p);
  const m=/^(\d+) of (\d+) listed skills matched$/.exec(s);
  if(m) return m[1]+' / '+m[2]+[' compétences en commun',' competencias coincidentes',' مهارات مطابقة'][i];
  if(lang==='fr')return s.replace(/Stage SUMMER/g,'Stage d’été').replace(/Stage INITIATION/g,'Stage d’initiation').replace(/\b(SUMMER|INITIATION)\b/g,tr);
  return s;
 }
}
