import { ApplicationStatus, InterviewStatus, OfferStatus } from './models';
import { translate as tr } from '../../i18n/i18n';

/** Human labels + tone for every enum the UI displays. Single source of truth for badges. */
export type Tone = 'neutral' | 'info' | 'primary' | 'accent' | 'success' | 'warning' | 'danger';

export const APPLICATION_STATUS: Record<ApplicationStatus, { label: string; tone: Tone; icon: string }> = {
  SUBMITTED: { label: tr('status.SUBMITTED'), tone: 'neutral', icon: 'send' },
  UNDER_REVIEW: { label: tr('status.UNDER_REVIEW'), tone: 'info', icon: 'eye' },
  SHORTLISTED: { label: tr('status.SHORTLISTED'), tone: 'primary', icon: 'star' },
  INTERVIEW_SCHEDULED: { label: tr('status.INTERVIEW_SCHEDULED'), tone: 'accent', icon: 'calendar-clock' },
  ACCEPTED: { label: tr('status.ACCEPTED'), tone: 'success', icon: 'circle-check' },
  REJECTED: { label: tr('status.REJECTED'), tone: 'danger', icon: 'circle-x' },
  WITHDRAWN: { label: tr('status.WITHDRAWN'), tone: 'neutral', icon: 'undo-2' },
};

export const PIPELINE_ORDER: ApplicationStatus[] = ['SUBMITTED', 'UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'ACCEPTED', 'REJECTED'];

export const OFFER_STATUS: Record<OfferStatus, { label: string; tone: Tone; icon: string }> = {
  DRAFT: { label: tr('offer.DRAFT'), tone: 'neutral', icon: 'pencil-line' },
  PUBLISHED: { label: tr('offer.PUBLISHED'), tone: 'success', icon: 'radio' },
  PAUSED: { label: tr('offer.PAUSED'), tone: 'warning', icon: 'pause' },
  CLOSED: { label: tr('offer.CLOSED'), tone: 'info', icon: 'lock' },
  EXPIRED: { label: tr('offer.EXPIRED'), tone: 'danger', icon: 'clock-exclamation-point' },
  ARCHIVED: { label: tr('offer.ARCHIVED'), tone: 'neutral', icon: 'archive' },
};

export const OFFER_ACTION: Record<OfferStatus, string> = {
  get PUBLISHED() { return tr('ui.5656400564f2'); }, get PAUSED() { return tr('ui.781961bc81c2'); }, get CLOSED() { return tr('common.close'); }, get ARCHIVED() { return tr('ui.2621c6fd51a5'); }, get DRAFT() { return tr('ui.c4046f7b9b80'); }, get EXPIRED() { return tr('ui.3da5d6c17cd0'); },
};

export const INTERVIEW_STATUS: Record<InterviewStatus, { label: string; tone: Tone }> = {
  PROPOSED: { label: tr('interview.PROPOSED'), tone: 'warning' },
  CONFIRMED: { label: tr('interview.CONFIRMED'), tone: 'success' },
  RESCHEDULE_REQUESTED: { label: tr('interview.RESCHEDULE_REQUESTED'), tone: 'warning' },
  CANCELLED: { label: tr('interview.CANCELLED'), tone: 'danger' },
  COMPLETED: { label: tr('interview.COMPLETED'), tone: 'neutral' },
};

export const WORK_MODE: Record<string, string> = { get ONSITE() { return tr('ui.4eabb64cc9a7'); }, get HYBRID() { return tr('ui.8e01f6bc7795'); }, get REMOTE() { return tr('ui.c93f6536dcfb'); }, get ANY() { return tr('ui.322444d3bb52'); } };
export const INTERNSHIP_TYPE: Record<string, string> = { get PFE() { return tr('ui.ed54194c36fc'); }, get PFA() { return tr('ui.6aa79e33cb32'); }, get INITIATION() { return tr('ui.98bb44b96af8'); }, get SUMMER() { return tr('ui.7c92fc5cf65f'); }, get ANY() { return tr('ui.f269270c60bb'); } };
export const TYPE_SHORT: Record<string, string> = { PFE: 'PFE', PFA: 'PFA', get INITIATION() { return tr('ui.98bb44b96af8'); }, get SUMMER() { return tr('ui.7c92fc5cf65f'); } };
export const LEVEL: Record<string, string> = { get ANY() { return tr('ui.6b4fde372a29'); }, BAC_2: 'Bac+2', BAC_3: 'Bac+3', BAC_4: 'Bac+4', BAC_5: 'Bac+5' };
export const SKILL_FAMILY: Record<string, string> = {
  get FRONTEND() { return tr('ui.152d1cf2d912'); }, get BACKEND() { return tr('ui.e758ca64563f'); }, get DATA_AI() { return tr('ui.6c99346744b5'); }, get DEVOPS_CLOUD() { return tr('ui.61df056828e6'); }, get MOBILE() { return tr('ui.b1d702459399'); },
  get DESIGN() { return tr('ui.59b035367211'); }, get SECURITY() { return tr('insights.family.SECURITY'); }, get BUSINESS() { return tr('ui.d6663dda5fe9'); }, get EMBEDDED() { return tr('ui.0fd17b94c957'); }, get SOFT_SKILL() { return tr('ui.1dfc0500e9bd'); },
};
export const SKILL_LEVEL = ['', tr('insights.level.1'), tr('insights.level.2'), tr('insights.level.3'), tr('insights.level.4'), tr('insights.level.5')];
