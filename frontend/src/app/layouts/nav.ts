import { Role } from '../core/api/models';
import { TranslationKey } from '../i18n/en';

export interface NavItem { label: TranslationKey; icon: string; path: string; exact?: boolean; }

/** Sidebar navigation per role (also feeds the command palette). Labels are i18n keys. */
export const NAV: Record<Role, NavItem[]> = {
  STUDENT: [
    { label: 'nav.dashboard', icon: 'layout-dashboard', path: '/student', exact: true },
    { label: 'nav.explore', icon: 'compass', path: '/student/explore' },
    { label: 'nav.applications', icon: 'kanban', path: '/student/applications' },
    { label: 'nav.interviews', icon: 'calendar-days', path: '/student/interviews' },
    { label: 'nav.saved', icon: 'bookmark', path: '/student/saved' },
    { label: 'nav.insights', icon: 'sparkles', path: '/student/insights' },
    { label: 'nav.messages', icon: 'messages-square', path: '/student/messages' },
    { label: 'nav.profile', icon: 'user-round', path: '/student/profile' },
    { label: 'nav.settings', icon: 'settings', path: '/settings' },
  ],
  RECRUITER: [
    { label: 'nav.dashboard', icon: 'layout-dashboard', path: '/recruiter', exact: true },
    { label: 'nav.offers', icon: 'briefcase', path: '/recruiter/offers' },
    { label: 'nav.interviews', icon: 'calendar-days', path: '/recruiter/interviews' },
    { label: 'nav.messages', icon: 'messages-square', path: '/recruiter/messages' },
    { label: 'nav.team', icon: 'users', path: '/recruiter/team' },
    { label: 'nav.companyProfile', icon: 'building', path: '/recruiter/company' },
    { label: 'nav.settings', icon: 'settings', path: '/settings' },
  ],
  ADMIN: [
    { label: 'nav.overview', icon: 'layout-dashboard', path: '/admin', exact: true },
    { label: 'nav.users', icon: 'users', path: '/admin/users' },
    { label: 'nav.companies', icon: 'building', path: '/admin/companies' },
    { label: 'nav.offers', icon: 'briefcase', path: '/admin/offers' },
    { label: 'nav.reports', icon: 'flag', path: '/admin/reports' },
    { label: 'nav.catalog', icon: 'tags', path: '/admin/catalog' },
    { label: 'nav.audit', icon: 'scroll-text', path: '/admin/audit' },
    { label: 'nav.settings', icon: 'settings', path: '/settings' },
  ],
};
