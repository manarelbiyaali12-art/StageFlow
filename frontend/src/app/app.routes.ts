import { translate } from './i18n/i18n';
import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/role.guard';
/**
 * Every feature page is lazy-loaded (loadComponent): its code is downloaded only when visited.
 * Guards protect the UX; the API protects the data.
 */
export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./layouts/public-layout.component').then((m) => m.PublicLayoutComponent),
    children: [
      { path: '', title: 'StageFlow — ' + translate('footer.tagline'), loadComponent: () => import('./features/public/landing.component').then((m) => m.LandingComponent) },
      { path: 'internships', title: translate('page.explore.title') + ' · StageFlow', loadComponent: () => import('./features/public/explore.component').then((m) => m.ExploreComponent) },
      { path: 'internships/:id', title: translate('ui.d543318b08ce') + ' · StageFlow', loadComponent: () => import('./features/public/internship-detail.component').then((m) => m.InternshipDetailComponent) },
      { path: 'companies', title: translate('nav.companies') + ' · StageFlow', loadComponent: () => import('./features/public/companies.component').then((m) => m.CompaniesComponent) },
      { path: 'companies/:slug', title: translate('ui.7a1994999d18') + ' · StageFlow', loadComponent: () => import('./features/public/company-profile.component').then((m) => m.CompanyProfileComponent) },
      { path: 'how-it-works', title: translate('nav.howItWorks') + ' · StageFlow', loadComponent: () => import('./features/public/static-pages').then((m) => m.HowItWorksComponent) },
      { path: 'privacy', title: translate('footer.privacy') + ' · StageFlow', loadComponent: () => import('./features/public/static-pages').then((m) => m.LegalComponent) },
      { path: 'terms', title: translate('footer.terms') + ' · StageFlow', loadComponent: () => import('./features/public/static-pages').then((m) => m.LegalComponent) },
      { path: 'login', title: translate('auth.login.submit') + ' · StageFlow', canActivate: [guestGuard], loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent) },
      { path: 'register', title: translate('auth.register.submit') + ' · StageFlow', canActivate: [guestGuard], loadComponent: () => import('./features/auth/register.component').then((m) => m.RegisterComponent) },
      { path: 'check-email', title: translate('auth.check.title') + ' · StageFlow', loadComponent: () => import('./features/auth/account-pages').then((m) => m.CheckEmailComponent) },
      { path: 'verify-email', title: translate('route.localized.0') + ' · StageFlow', loadComponent: () => import('./features/auth/account-pages').then((m) => m.VerifyEmailComponent) },
      { path: 'forgot-password', title: translate('auth.login.forgot') + ' · StageFlow', canActivate: [guestGuard], loadComponent: () => import('./features/auth/account-pages').then((m) => m.ForgotPasswordComponent) },
      { path: 'reset-password', title: translate('route.localized.1') + ' · StageFlow', loadComponent: () => import('./features/auth/account-pages').then((m) => m.ResetPasswordComponent) },
      { path: 'invitations/accept', title: translate('route.localized.2') + ' · StageFlow', loadComponent: () => import('./features/auth/invitation-accept.component').then((m) => m.InvitationAcceptComponent) },
      { path: 'forbidden', title: translate('ui.64343a83ad8c') + ' · StageFlow', loadComponent: () => import('./features/public/static-pages').then((m) => m.ForbiddenComponent) },
    ],
  },
  {
    path: 'student',
    canActivate: [roleGuard('STUDENT')],
    loadComponent: () => import('./layouts/app-shell.component').then((m) => m.AppShellComponent),
    children: [
      { path: '', title: translate('nav.dashboard') + ' · StageFlow', loadComponent: () => import('./features/student/student-dashboard.component').then((m) => m.StudentDashboardComponent) },
      { path: 'onboarding', title: translate('ui.f04e4186e42d') + ' · StageFlow', loadComponent: () => import('./features/student/onboarding.component').then((m) => m.OnboardingComponent) },
      { path: 'profile', title: translate('nav.profile') + ' · StageFlow', loadComponent: () => import('./features/student/profile.component').then((m) => m.ProfileComponent) },
      { path: 'explore', title: translate('nav.explore') + ' · StageFlow', loadComponent: () => import('./features/public/explore.component').then((m) => m.ExploreComponent) },
      { path: 'applications', title: translate('nav.applications') + ' · StageFlow', loadComponent: () => import('./features/student/applications.component').then((m) => m.ApplicationsComponent) },
      { path: 'applications/:id', title: translate('ui.04b46a8bfe63') + ' · StageFlow', loadComponent: () => import('./features/student/application-detail.component').then((m) => m.ApplicationDetailComponent) },
      { path: 'interviews', title: translate('nav.interviews') + ' · StageFlow', loadComponent: () => import('./features/student/interviews.component').then((m) => m.StudentInterviewsComponent) },
      { path: 'saved', title: translate('nav.saved') + ' · StageFlow', loadComponent: () => import('./features/student/saved.component').then((m) => m.SavedComponent) },
      { path: 'insights', title: translate('insights.title') + ' · StageFlow', loadComponent: () => import('./features/student/insights.component').then((m) => m.InsightsComponent) },
      { path: 'messages', title: translate('page.messages.title') + ' · StageFlow', loadComponent: () => import('./shared/messages-route.component').then(m => m.StudentMessages) },
      { path: 'messages/:id', title: translate('page.messages.title') + ' · StageFlow', loadComponent: () => import('./shared/messages-route.component').then(m => m.StudentMessages) },
    ],
  },
  {
    path: 'recruiter',
    canActivate: [roleGuard('RECRUITER')],
    loadComponent: () => import('./layouts/app-shell.component').then((m) => m.AppShellComponent),
    children: [
      { path: '', title: translate('shell.recruiter') + ' · StageFlow', loadComponent: () => import('./features/recruiter/recruiter-dashboard.component').then((m) => m.RecruiterDashboardComponent) },
      { path: 'offers', title: translate('nav.offers') + ' · StageFlow', loadComponent: () => import('./features/recruiter/offers.component').then((m) => m.RecruiterOffersComponent) },
      { path: 'offers/new', title: translate('ui.ad43a620f2ea') + ' · StageFlow', loadComponent: () => import('./features/recruiter/offer-editor.component').then((m) => m.OfferEditorComponent) },
      { path: 'offers/:id', redirectTo: 'offers/:id/edit' },
      { path: 'offers/:id/edit', title: translate('route.localized.3') + ' · StageFlow', loadComponent: () => import('./features/recruiter/offer-editor.component').then((m) => m.OfferEditorComponent) },
      { path: 'offers/:id/pipeline', title: translate('ui.32b1d5a78493') + ' · StageFlow', loadComponent: () => import('./features/recruiter/pipeline.component').then((m) => m.PipelineComponent) },
      { path: 'interviews', title: translate('nav.interviews') + ' · StageFlow', loadComponent: () => import('./features/recruiter/recruiter-interviews.component').then((m) => m.RecruiterInterviewsComponent) },
      { path: 'team', title: translate('nav.team') + ' · StageFlow', loadComponent: () => import('./features/recruiter/team/team.component').then((m) => m.TeamComponent) },
      { path: 'company', title: translate('nav.companyProfile') + ' · StageFlow', loadComponent: () => import('./features/recruiter/company-edit.component').then((m) => m.CompanyEditComponent) },
      { path: 'messages', title: translate('page.messages.title') + ' · StageFlow', loadComponent: () => import('./shared/messages-route.component').then(m => m.RecruiterMessages) },
      { path: 'messages/:id', title: translate('page.messages.title') + ' · StageFlow', loadComponent: () => import('./shared/messages-route.component').then(m => m.RecruiterMessages) },
    ],
  },
  {
    path: 'admin',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./layouts/app-shell.component').then((m) => m.AppShellComponent),
    children: [
      { path: '', title: translate('shell.admin') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-dashboard/admin-dashboard.component').then((m) => m.AdminDashboardComponent) },
      { path: 'users', title: translate('nav.users') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-users/admin-users.component').then((m) => m.AdminUsersComponent) },
      { path: 'companies', title: translate('nav.companies') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-companies/admin-companies.component').then((m) => m.AdminCompaniesComponent) },
      { path: 'offers', title: translate('route.localized.4') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-offers/admin-offers.component').then((m) => m.AdminOffersComponent) },
      { path: 'reports', title: translate('nav.reports') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-reports/admin-reports.component').then((m) => m.AdminReportsComponent) },
      { path: 'catalog', title: translate('nav.catalog') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-catalog/admin-catalog.component').then((m) => m.AdminCatalogComponent) },
      { path: 'audit', title: translate('nav.audit') + ' · StageFlow', loadComponent: () => import('./features/admin/admin-audit/admin-audit.component').then((m) => m.AdminAuditComponent) },
    ],
  },
  {
    path: 'settings',
    canActivate: [authGuard],
    loadComponent: () => import('./layouts/app-shell.component').then((m) => m.AppShellComponent),
    children: [{ path: '', title: translate('settings.title') + ' · StageFlow', loadComponent: () => import('./features/settings/settings.component').then((m) => m.SettingsComponent) }],
  },
  {
    path: '**',
    loadComponent: () => import('./layouts/public-layout.component').then((m) => m.PublicLayoutComponent),
    children: [{ path: '', title: translate('route.localized.5') + ' · StageFlow', loadComponent: () => import('./features/public/static-pages').then((m) => m.NotFoundComponent) }],
  },
];
