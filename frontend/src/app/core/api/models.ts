// TypeScript mirrors of the backend DTOs (the API contract).
// Keep in sync with the Java records in backend/.../*Dtos.java.
export type Role = 'STUDENT' | 'RECRUITER' | 'ADMIN';
export type WorkMode = 'ONSITE' | 'HYBRID' | 'REMOTE';
export type InternshipType = 'PFE' | 'PFA' | 'INITIATION' | 'SUMMER';
export type RequiredLevel = 'ANY' | 'BAC_2' | 'BAC_3' | 'BAC_4' | 'BAC_5';
export type StudyLevel = 'BAC_2' | 'BAC_3' | 'BAC_4' | 'BAC_5';
export type OfferStatus = 'DRAFT' | 'PUBLISHED' | 'PAUSED' | 'CLOSED' | 'EXPIRED' | 'ARCHIVED';
export type ApplicationStatus =
  | 'SUBMITTED' | 'UNDER_REVIEW' | 'SHORTLISTED' | 'INTERVIEW_SCHEDULED' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN';
export type InterviewStatus = 'PROPOSED' | 'CONFIRMED' | 'RESCHEDULE_REQUESTED' | 'CANCELLED' | 'COMPLETED';
export type InterviewMode = 'ONLINE' | 'ONSITE' | 'PHONE';
export type SkillFamily =
  | 'FRONTEND' | 'BACKEND' | 'DATA_AI' | 'DEVOPS_CLOUD' | 'MOBILE' | 'DESIGN' | 'SECURITY' | 'BUSINESS' | 'EMBEDDED' | 'SOFT_SKILL';

export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number; }

export interface ProblemDetail { type?: string; title?: string; status: number; detail?: string; code?: string; errors?: Record<string, string>; }

export interface Me {
  id: number; email: string; fullName: string; role: Role;
  companyId?: number; companyName?: string; companySlug?: string; companyRole?: 'OWNER' | 'MEMBER';
  onboardingComplete: boolean; emailVerified: boolean;
}

/** One signed-in device. `device` is a coarse, language-neutral label ("Chrome · Windows") or "Unknown device". */
export interface AccountSession { id: string; device: string; createdAt: string; lastActiveAt: string; current: boolean; }

export interface DeletionStatus { requested: boolean; requestedAt: string | null; scheduledAt: string | null; }

export interface Skill { id: number; name: string; slug: string; family: SkillFamily; }
export interface Category { id: number; name: string; slug: string; }

export interface CompanyRef { id: number; name: string; slug: string; brandColor?: string; verified: boolean; city?: string; }
export interface OfferSkill { skillId: number; name: string; required: boolean; }

export interface OfferCard {
  id: number; title: string; summary: string; company: CompanyRef; category?: Category; city: string;
  workMode: WorkMode; type: InternshipType; level: RequiredLevel; durationMonths: number; stipendMad?: number;
  deadline: string; publishedAt?: string; status: OfferStatus; skills: OfferSkill[];
}

export interface OfferDetail extends OfferCard {
  description: string; missions?: string; requirements?: string; companyTagline?: string; companySize?: string;
  companySector?: string; positions: number; startDate?: string; viewCount: number; openForApplications: boolean;
}

export interface RecruiterOffer {
  offer: OfferDetail; applicationsCount: number; newApplicationsCount: number;
  allowedTransitions: OfferStatus[]; moderationNote?: string; updatedAt: string;
}

export interface OfferUpsert {
  title: string; summary: string; description: string; missions?: string | null; requirements?: string | null; city: string;
  workMode: WorkMode; type: InternshipType; level: RequiredLevel; durationMonths: number; stipendMad?: number | null;
  positions: number; startDate?: string | null; deadline: string; categoryId?: number | null;
  skills: { skillId: number; required: boolean }[];
}

export interface Criterion { key: string; label: string; weight: number; earned: number; satisfied: boolean; detail: string; }
/** Smart Match 2.0 text analysis (computed on the server, no external AI service). */
export interface SemanticInsight {
  /** The API omits null fields (Jackson non_null): absent = not computed. */
  similarityPercentile?: number; sharedTerms: string[]; cvSkillsNotInProfile: string[]; offerTextSkills: string[];
  note?: 'NO_PROFILE_TEXT' | 'SMALL_CORPUS' | 'INSUFFICIENT_CONCEPTS';
}
export interface MatchResult {
  score: number; band: 'EXCELLENT' | 'GOOD' | 'FAIR' | 'LOW'; criteria: Criterion[]; matchedSkills: string[];
  missingRequiredSkills: string[]; missingNiceToHaveSkills: string[]; suggestions: string[];
  /** rules-v1 = transparent rules only; hybrid-v2 = rules 80 % + text similarity 20 %. Optional: older payloads omit it. */
  engine?: 'rules-v1' | 'hybrid-v2' | 'concepts-v3' | 'python-concepts-v1'; semantic?: SemanticInsight | null;
}
export interface EvaluationBucket { band: string; decided: number; positives: number; positiveRate?: number; }
export interface MatchingEvaluation {
  status: 'OK' | 'INSUFFICIENT_DATA'; decided: number; positives: number; negatives: number; auc?: number;
  byBand: EvaluationBucket[]; method: string; caveats: string[];
}
export interface Recommendation { offer: OfferCard; score: number; band: string; reasons: string[]; }
export interface SkillDemand { skillId: number; name: string; family: SkillFamily; demand: number; owned: boolean; level?: number; }
export interface SkillGapReport {
  offersAnalyzed: number; topDemanded: SkillDemand[]; missing: SkillDemand[]; strengths: SkillDemand[];
  projectIdeas: string[]; familyCoverage: Record<string, number>;
}

export interface SkillLevel { skillId: number; name: string; family: SkillFamily; level: number; }
export interface ResumeDto {
  id: number; label: string; originalFilename: string; sizeBytes: number; uploadedAt: string;
  textStatus?: 'EXTRACTED' | 'EMPTY' | 'FAILED';
}
export interface ChecklistItem { key: string; label: string; done: boolean; }
export interface StudentProfile {
  id: number; userId: number; fullName: string; email: string; headline?: string; bio?: string; university?: string; degree?: string;
  studyLevel?: StudyLevel; domain?: Category; city?: string; linkedinUrl?: string; githubUrl?: string; portfolioUrl?: string;
  availableFrom?: string; preferredWorkMode?: string; preferredType?: string; preferredCities: string[]; languages?: string;
  publicProfile: boolean; skills: SkillLevel[]; resumes: ResumeDto[]; completeness: number; checklist: ChecklistItem[];
}

export interface HistoryEntry { id: number; from?: ApplicationStatus; to: ApplicationStatus; changedBy: string; note?: string; at: string; }
export interface InterviewDto {
  id: number; applicationId: number; offerId: number; offerTitle: string; companyName: string; candidateName?: string;
  scheduledAt: string; durationMinutes: number; mode: InterviewMode; location?: string; meetingUrl?: string; instructions?: string;
  status: InterviewStatus; studentMessage?: string; internalNotes?: string;
}
export interface StudentApplication {
  id: number; offerId: number; offerTitle: string; company: CompanyRef; city: string; status: ApplicationStatus;
  matchScore?: number; submittedAt: string; updatedAt: string; withdrawable: boolean;
}
export interface StudentApplicationDetail {
  summary: StudentApplication; coverLetter?: string; resumeFilename?: string; history: HistoryEntry[];
  interviews: InterviewDto[]; conversationId?: number;
}
export interface PipelineCard {
  id: number; profileId: number; candidateName: string; headline?: string; university?: string; studyLevel?: string;
  matchScore?: number; status: ApplicationStatus; submittedAt: string; updatedAt: string; topSkills: string[];
  allowedTargets: ApplicationStatus[];
}
export interface Pipeline { offerId: number; offerTitle: string; cards: PipelineCard[]; }
export interface CandidateProfile {
  profileId: number; fullName: string; email: string; headline?: string; bio?: string; university?: string; degree?: string;
  studyLevel?: string; domain?: string; city?: string; linkedinUrl?: string; githubUrl?: string; portfolioUrl?: string;
  availableFrom?: string; languages?: string; skills: SkillLevel[];
}
export interface NoteDto { id: number; author: string; body: string; createdAt: string; }
export interface RecruiterApplicationDetail {
  card: PipelineCard; offerId: number; offerTitle: string; candidate: CandidateProfile; coverLetter?: string;
  resumeFilename?: string; liveMatch: MatchResult; history: HistoryEntry[]; notes: NoteDto[]; interviews: InterviewDto[];
  conversationId?: number;
}

export interface NotificationDto { id: number; type: string; title: string; body?: string; link?: string; readAt?: string; createdAt: string; }

export interface ConversationSummary {
  id: number; applicationId: number; offerTitle: string; counterpartName: string; counterpartSubtitle?: string;
  lastMessage?: string; lastMessageAt?: string; unread: boolean;
}
export interface MessageDto { id: number; senderId: number; senderName: string; mine: boolean; body: string; sentAt: string; }
export interface ThreadDto { conversation: ConversationSummary; messages: MessageDto[]; }

export interface FavoriteDto { id: number; offer: OfferCard; open: boolean; daysLeft: number; savedAt: string; }

export interface TeamMember { userId: number; fullName: string; jobTitle?: string; role: 'OWNER' | 'MEMBER'; }
export interface CompanyCard { id: number; name: string; slug: string; sector?: string; sizeRange?: string; city?: string; tagline?: string; brandColor?: string; verified: boolean; openOffers: number; }
export interface CompanyProfile {
  id: number; name: string; slug: string; sector?: string; sizeRange?: string; website?: string; city?: string; tagline?: string;
  description?: string; culture?: string; benefits?: string; linkedinUrl?: string; brandColor?: string; verified: boolean;
  createdAt: string; openOffers: OfferCard[]; team: TeamMember[];
}

export interface WeekPoint { weekStart: string; value: number; }
export interface ActivityItem { title: string; detail?: string; status: string; at: string; link?: string; }
export interface StudentDashboard {
  firstName: string; profileCompleteness: number; totalApplications: number; byStatus: Record<string, number>;
  responseRate: number; upcomingInterviews: number; applicationsPerWeek: WeekPoint[]; recentActivity: ActivityItem[];
  nextInterviews: InterviewDto[]; recommendations: Recommendation[]; latestApplications: StudentApplication[]; savedOffers: number;
}
export interface FunnelStage { key: string; label: string; count: number; }
export interface OfferPerformance { offerId: number; title: string; status: string; views: number; applications: number; shortlisted: number; accepted: number; conversionRate: number; }
export interface RecruiterDashboard {
  companyName: string; companyVerified: boolean; offersByStatus: Record<string, number>; totalApplications: number;
  newApplicationsThisWeek: number; byStatus: Record<string, number>; upcomingInterviews: number; avgHoursToFirstResponse?: number;
  shortlistRate: number; acceptanceRate: number; funnel: FunnelStage[]; applicationsPerWeek: WeekPoint[];
  offers: OfferPerformance[]; recentActivity: ActivityItem[]; topRequestedSkills: Record<string, number>[];
}
export interface AdminDashboard {
  users: number; students: number; recruiters: number; companies: number; verifiedCompanies: number; offers: number;
  openOffers: number; applications: number; applicationsLast30Days: number; openReports: number;
  offersByStatus: Record<string, number>; signupsPerWeek: WeekPoint[]; applicationsPerWeek: WeekPoint[]; recentAudit: ActivityItem[];
}
export interface PublicStats { openOffers: number; companies: number; students: number; applications: number; topCities: Record<string, number>[]; }

export interface UserSummary { id: number; email: string; fullName: string; role: Role; status: 'ACTIVE' | 'SUSPENDED'; createdAt: string; lastLoginAt?: string; }
export interface AdminCompany { id: number; name: string; slug: string; sector?: string; city?: string; verified: boolean; createdAt: string; members: number; offers: number; }
export interface AdminOffer { id: number; title: string; companyName: string; status: OfferStatus; moderationNote?: string; publishedAt?: string; applications: number; openReports: number; }
export interface ReportDto { id: number; offerId: number; offerTitle: string; companyName: string; reporterEmail: string; reason: string; details?: string; status: string; resolution?: string; createdAt: string; resolvedAt?: string; }
export interface AuditDto { id: number; actorId?: number; actorEmail?: string; action: string; targetType?: string; targetId?: number; details?: string; createdAt: string; }

export interface NotificationPreferences {
  emailApplicationUpdates: boolean; emailInterviews: boolean; emailMessages: boolean; emailWeeklyDigest: boolean;
}

export interface TeamMemberDto { id: number; userId: number; fullName: string; email: string; jobTitle?: string; role: 'OWNER' | 'MEMBER'; joinedAt: string; you: boolean; }
export interface InvitationDto { id: number; email: string; role: 'OWNER' | 'MEMBER'; status: 'PENDING' | 'ACCEPTED' | 'REVOKED' | 'EXPIRED'; invitedBy?: string; createdAt: string; expiresAt: string; }
export interface TeamDto { members: TeamMemberDto[]; invitations: InvitationDto[]; canManage: boolean; }
export interface InvitationPreview { companyName: string; email: string; role: 'OWNER' | 'MEMBER'; status: string; accountExists: boolean; }
