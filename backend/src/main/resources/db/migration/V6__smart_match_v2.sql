-- =====================================================================
-- V6 — Smart Match 2.0 (local text analysis, no external AI service)
-- Additive only: existing rows keep working (NULL = "text not extracted yet").
-- =====================================================================

-- Plain text extracted from the uploaded PDF (PDFBox), used to detect skills and compute text similarity.
-- text_status: EXTRACTED | EMPTY (scanned/image-only PDF) | FAILED (unreadable). NULL = not processed yet.
ALTER TABLE resumes
    ADD COLUMN extracted_text MEDIUMTEXT  NULL AFTER size_bytes,
    ADD COLUMN text_status    VARCHAR(20) NULL AFTER extracted_text,
    ADD CONSTRAINT ck_resumes_text_status CHECK (text_status IS NULL OR text_status IN ('EXTRACTED', 'EMPTY', 'FAILED'));

-- Synonyms / spellings of catalog skills (stored NORMALIZED: lower case, no accents, punctuation -> space).
-- One alias belongs to exactly one skill (UNIQUE), so "k8s" can never mean two things.
CREATE TABLE skill_aliases (
    id       BIGINT      NOT NULL AUTO_INCREMENT,
    skill_id BIGINT      NOT NULL,
    alias    VARCHAR(80) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_skill_aliases_alias UNIQUE (alias),
    CONSTRAINT fk_skill_aliases_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Seed aliases by skill NAME (not id), so this works whatever ids the catalog has.
-- A skill renamed or deleted by an admin simply gets no alias (INSERT ... SELECT inserts 0 rows).

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'angularjs' FROM skills WHERE name = 'Angular'
UNION ALL SELECT id, 'angular js' FROM skills WHERE name = 'Angular';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'reactjs' FROM skills WHERE name = 'React'
UNION ALL SELECT id, 'react js' FROM skills WHERE name = 'React';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'vue' FROM skills WHERE name = 'Vue.js'
UNION ALL SELECT id, 'vuejs' FROM skills WHERE name = 'Vue.js'
UNION ALL SELECT id, 'vue 3' FROM skills WHERE name = 'Vue.js';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'js' FROM skills WHERE name = 'JavaScript'
UNION ALL SELECT id, 'ecmascript' FROM skills WHERE name = 'JavaScript'
UNION ALL SELECT id, 'es6' FROM skills WHERE name = 'JavaScript';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'html5' FROM skills WHERE name = 'HTML';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'css3' FROM skills WHERE name = 'CSS';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'sass' FROM skills WHERE name = 'SCSS';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'tailwind' FROM skills WHERE name = 'Tailwind CSS'
UNION ALL SELECT id, 'tailwindcss' FROM skills WHERE name = 'Tailwind CSS';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'java ee' FROM skills WHERE name = 'Java'
UNION ALL SELECT id, 'jakarta ee' FROM skills WHERE name = 'Java'
UNION ALL SELECT id, 'j2ee' FROM skills WHERE name = 'Java';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'springboot' FROM skills WHERE name = 'Spring Boot'
UNION ALL SELECT id, 'spring framework' FROM skills WHERE name = 'Spring Boot'
UNION ALL SELECT id, 'spring mvc' FROM skills WHERE name = 'Spring Boot';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'nodejs' FROM skills WHERE name = 'Node.js';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'python3' FROM skills WHERE name = 'Python';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'fast api' FROM skills WHERE name = 'FastAPI';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'csharp' FROM skills WHERE name = 'C#'
UNION ALL SELECT id, 'c sharp' FROM skills WHERE name = 'C#';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'dotnet' FROM skills WHERE name = '.NET'
UNION ALL SELECT id, 'asp net' FROM skills WHERE name = '.NET'
UNION ALL SELECT id, 'asp net core' FROM skills WHERE name = '.NET'
UNION ALL SELECT id, 'net core' FROM skills WHERE name = '.NET';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'golang' FROM skills WHERE name = 'Go';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'rest api' FROM skills WHERE name = 'REST APIs'
UNION ALL SELECT id, 'restful' FROM skills WHERE name = 'REST APIs'
UNION ALL SELECT id, 'api rest' FROM skills WHERE name = 'REST APIs'
UNION ALL SELECT id, 'apis rest' FROM skills WHERE name = 'REST APIs'
UNION ALL SELECT id, 'api restful' FROM skills WHERE name = 'REST APIs'
UNION ALL SELECT id, 'web services rest' FROM skills WHERE name = 'REST APIs';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'microservice' FROM skills WHERE name = 'Microservices'
UNION ALL SELECT id, 'micro services' FROM skills WHERE name = 'Microservices'
UNION ALL SELECT id, 'micro service' FROM skills WHERE name = 'Microservices';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'postgres' FROM skills WHERE name = 'PostgreSQL'
UNION ALL SELECT id, 'postgre' FROM skills WHERE name = 'PostgreSQL'
UNION ALL SELECT id, 'psql' FROM skills WHERE name = 'PostgreSQL';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'mongo' FROM skills WHERE name = 'MongoDB';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'sklearn' FROM skills WHERE name = 'Scikit-learn';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'torch' FROM skills WHERE name = 'PyTorch';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'natural language processing' FROM skills WHERE name = 'NLP'
UNION ALL SELECT id, 'traitement du langage naturel' FROM skills WHERE name = 'NLP'
UNION ALL SELECT id, 'traitement automatique du langage' FROM skills WHERE name = 'NLP';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'vision par ordinateur' FROM skills WHERE name = 'Computer Vision'
UNION ALL SELECT id, 'opencv' FROM skills WHERE name = 'Computer Vision';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'ml' FROM skills WHERE name = 'Machine Learning'
UNION ALL SELECT id, 'apprentissage automatique' FROM skills WHERE name = 'Machine Learning';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'powerbi' FROM skills WHERE name = 'Power BI';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'apache spark' FROM skills WHERE name = 'Spark'
UNION ALL SELECT id, 'pyspark' FROM skills WHERE name = 'Spark';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'statistique' FROM skills WHERE name = 'Statistics'
UNION ALL SELECT id, 'statistiques' FROM skills WHERE name = 'Statistics'
UNION ALL SELECT id, 'stats' FROM skills WHERE name = 'Statistics';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'dockerfile' FROM skills WHERE name = 'Docker'
UNION ALL SELECT id, 'docker compose' FROM skills WHERE name = 'Docker';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'k8s' FROM skills WHERE name = 'Kubernetes'
UNION ALL SELECT id, 'kube' FROM skills WHERE name = 'Kubernetes';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'cicd' FROM skills WHERE name = 'CI/CD'
UNION ALL SELECT id, 'continuous integration' FROM skills WHERE name = 'CI/CD'
UNION ALL SELECT id, 'integration continue' FROM skills WHERE name = 'CI/CD'
UNION ALL SELECT id, 'continuous delivery' FROM skills WHERE name = 'CI/CD'
UNION ALL SELECT id, 'deploiement continu' FROM skills WHERE name = 'CI/CD';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'github action' FROM skills WHERE name = 'GitHub Actions';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'amazon web services' FROM skills WHERE name = 'AWS';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'microsoft azure' FROM skills WHERE name = 'Azure';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'gcp' FROM skills WHERE name = 'Google Cloud'
UNION ALL SELECT id, 'google cloud platform' FROM skills WHERE name = 'Google Cloud';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'swiftui' FROM skills WHERE name = 'Swift';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'reactnative' FROM skills WHERE name = 'React Native';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'android studio' FROM skills WHERE name = 'Android';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'ui' FROM skills WHERE name = 'UI Design'
UNION ALL SELECT id, 'interface design' FROM skills WHERE name = 'UI Design'
UNION ALL SELECT id, 'conception d interface' FROM skills WHERE name = 'UI Design'
UNION ALL SELECT id, 'conception ui' FROM skills WHERE name = 'UI Design';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'ux' FROM skills WHERE name = 'UX Research'
UNION ALL SELECT id, 'user research' FROM skills WHERE name = 'UX Research'
UNION ALL SELECT id, 'recherche utilisateur' FROM skills WHERE name = 'UX Research';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'prototypage' FROM skills WHERE name = 'Prototyping'
UNION ALL SELECT id, 'prototype' FROM skills WHERE name = 'Prototyping'
UNION ALL SELECT id, 'prototypes' FROM skills WHERE name = 'Prototyping';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'design system' FROM skills WHERE name = 'Design Systems';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'securite reseau' FROM skills WHERE name = 'Network Security'
UNION ALL SELECT id, 'securite des reseaux' FROM skills WHERE name = 'Network Security';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'pentest' FROM skills WHERE name = 'Penetration Testing'
UNION ALL SELECT id, 'pentesting' FROM skills WHERE name = 'Penetration Testing'
UNION ALL SELECT id, 'test d intrusion' FROM skills WHERE name = 'Penetration Testing'
UNION ALL SELECT id, 'tests d intrusion' FROM skills WHERE name = 'Penetration Testing';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'cryptographie' FROM skills WHERE name = 'Cryptography';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'agile' FROM skills WHERE name = 'Agile/Scrum'
UNION ALL SELECT id, 'scrum' FROM skills WHERE name = 'Agile/Scrum'
UNION ALL SELECT id, 'methode agile' FROM skills WHERE name = 'Agile/Scrum'
UNION ALL SELECT id, 'methodes agiles' FROM skills WHERE name = 'Agile/Scrum'
UNION ALL SELECT id, 'methodologie agile' FROM skills WHERE name = 'Agile/Scrum';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'product manager' FROM skills WHERE name = 'Product Management'
UNION ALL SELECT id, 'gestion de produit' FROM skills WHERE name = 'Product Management';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'marketing digital' FROM skills WHERE name = 'Digital Marketing'
UNION ALL SELECT id, 'marketing numerique' FROM skills WHERE name = 'Digital Marketing';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'analyse de donnees' FROM skills WHERE name = 'Data Analysis'
UNION ALL SELECT id, 'data analytics' FROM skills WHERE name = 'Data Analysis'
UNION ALL SELECT id, 'data analyst' FROM skills WHERE name = 'Data Analysis';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'microsoft excel' FROM skills WHERE name = 'Excel';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'langage c' FROM skills WHERE name = 'C'
UNION ALL SELECT id, 'c language' FROM skills WHERE name = 'C'
UNION ALL SELECT id, 'ansi c' FROM skills WHERE name = 'C';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'cpp' FROM skills WHERE name = 'C++';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'c embarque' FROM skills WHERE name = 'Embedded C'
UNION ALL SELECT id, 'systemes embarques' FROM skills WHERE name = 'Embedded C'
UNION ALL SELECT id, 'embedded systems' FROM skills WHERE name = 'Embedded C';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'internet of things' FROM skills WHERE name = 'IoT'
UNION ALL SELECT id, 'internet des objets' FROM skills WHERE name = 'IoT';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'modelisation financiere' FROM skills WHERE name = 'Financial Modeling'
UNION ALL SELECT id, 'financial modelling' FROM skills WHERE name = 'Financial Modeling';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'team work' FROM skills WHERE name = 'Teamwork'
UNION ALL SELECT id, 'travail en equipe' FROM skills WHERE name = 'Teamwork'
UNION ALL SELECT id, 'esprit d equipe' FROM skills WHERE name = 'Teamwork';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'resolution de problemes' FROM skills WHERE name = 'Problem Solving';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'anglais' FROM skills WHERE name = 'English';

INSERT INTO skill_aliases (skill_id, alias)
SELECT id, 'francais' FROM skills WHERE name = 'French';
