"""Reproducible fictional relevance benchmark, NOT independent human annotations."""
import csv, argparse, random
from pathlib import Path
# Split-specific role vocabularies and tasks; never reuse candidate or offer documents across splits.
ROLES = {
 'train': [('Java Spring SQL','développer une API de gestion des commandes','REST JPA MySQL'),('Python pandas scikit-learn','analyser des données de ventes','classification validation features'),('Angular TypeScript CSS','construire une interface web accessible','HTML composants RxJS'),('Linux Docker Git','automatiser les livraisons','CI containers Bash')],
 'val': [('Kotlin Android SQLite','créer une application mobile','mobile Jetpack navigation'),('R statistiques ggplot','étudier une enquête','analyse statistique visualisation'),('Figma UX prototypage','concevoir une interface utilisateur','wireframes design recherche'),('Terraform Kubernetes Prometheus','exploiter une infrastructure','cloud monitoring orchestration')],
 'test': [('C# ASP.NET PostgreSQL','concevoir un service de réservation','API Entity Framework SQL'),('Python PyTorch NLP','classer des documents multilingues','transformers tokens évaluation'),('React JavaScript accessibilité','développer un portail client','frontend composants tests'),('Ansible Linux réseau','configurer des serveurs','automatisation déploiement sécurité')]
}
CONTEXTS=['bibliothèque','atelier','association','laboratoire','coopérative','centre de formation','studio','observatoire']
def generate(path):
    rng=random.Random(417); rows=[]
    for split,roles in ROLES.items():
        for i,(skills,task,related) in enumerate(roles):
            for j,context in enumerate(CONTEXTS):
                cid=f'{split}-c-{i}-{j}'
                profile=f'Projet étudiant : {task} pour {context}. Compétences : {skills}. Pratique complémentaire : {related}.'
                # Two relevant and four non-relevant offers, including a lexical distractor.
                alternatives=[(f'Stage : {task}. Maîtrise de {skills}. Projet {context}.',1),
                    (f'Mission {context} : {related}. Connaissances en {skills.split()[0]} souhaitées.',1),
                    (f'Gestion administrative {context} : achats, contrats, facturation. Connaissance générale de {skills.split()[0]} appréciée.',0)]
                for k,(other,other_task,other_related) in enumerate(roles):
                    if k!=i: alternatives.append((f'Mission {context} : {other_task}. Exigences {other}. Dossier {split}-{i}-{j}-{k}.',0))
                rng.shuffle(alternatives)
                for k,(offer,label) in enumerate(alternatives): rows.append([cid,f'{cid}-o-{k}',profile,offer+f' Référence fictive {split}-{i}-{j}-{k}.',label,split])
    with path.open('x',encoding='utf8',newline='') as f:
        w=csv.writer(f);w.writerow(['candidate_id','offer_id','profile','offer','label','split']);w.writerows(rows)
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('output',type=Path);generate(p.parse_args().output)
