"""End-to-end executable plumbing test, not a scientific benchmark."""
import csv, json, subprocess, sys, tempfile, unittest
from pathlib import Path

class PipelineSmoke(unittest.TestCase):
    def test_training_report_contract(self):
        with tempfile.TemporaryDirectory() as d:
            base=Path(d); dataset=base/'synthetic.csv'; out=base/'out'
            with dataset.open('w',newline='',encoding='utf8') as f:
                writer=csv.writer(f);writer.writerow(['candidate_id','offer_id','profile','offer','label','split'])
                for split in ('train','val','test'):
                    for person in range(10):
                        group=f'{split}-{person}'
                        for relevance in (0,1):
                            writer.writerow([group,f'{group}-{relevance}',f'{group} Java Docker SQL',' '.join([group, 'Java Docker SQL' if relevance else 'Excel budget finance']),relevance,split])
            proc=subprocess.run([sys.executable,str(Path(__file__).with_name('independent_validation.py')),'--dataset',str(dataset),'--output',str(out),'--provenance','synthetic temporary fixture; pipeline smoke only','--synthetic-diagnostic'],capture_output=True,text=True,timeout=60)
            self.assertEqual(proc.returncode,0,proc.stderr)
            report=json.loads((out/'evaluation.json').read_text())
            self.assertEqual(report['test_selected']['n'],20)
            self.assertEqual(report['test_selected']['ranking']['evaluated_groups'],10)
            self.assertEqual(set(report['train_validation_ap_gap']),{'dummy','logistic','random_forest'})
            self.assertTrue((out/'research_model.joblib').is_file())
