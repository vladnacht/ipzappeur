# Faux serveur Xtream

Imite un panel Xtream Codes pour développer et tester IPZappeur sans vrai fournisseur. Python 3 et ffmpeg suffisent.

```bash
bash tools/fake-xtream/make-media.sh          # une fois : génère les flux de test
python3 tools/fake-xtream/server.py           # 30 000 chaînes sur le port 8080
curl http://127.0.0.1:8080/cut                # simule une panne du fournisseur
curl http://127.0.0.1:8080/restore            # rétablit
```

Identifiants : `test` / `test`. Depuis l'émulateur Android, le serveur est à `http://10.0.2.2:8080`.

Lien M3U : `http://10.0.2.2:8080/get.php?username=test&password=test&type=m3u_plus&output=ts`

Options : `--port`, `--channels`, `--user`, `--password`, `--verbose`.

Les réponses sont volontairement irrégulières, comme chez les vrais fournisseurs : numéros en chaîne ou absents, logos vides, catégorie inexistante, catégorie adulte.
