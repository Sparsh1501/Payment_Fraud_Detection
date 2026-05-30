INSERT INTO model_versions
    (version, training_date, auc_roc, precision_score, recall_score, fpr, is_active, model_path)
VALUES
    ('1.0.0', now(), 0.996, 0.519, 0.945, 0.0178, TRUE, 'models/fraud_model.pkl');
