CITE FIGEE (config/skyzer_beyond/city/)

quarters.json : récompenses de chaque quartier. "first" à la première réussite, "repeat" ensuite, "resonance" en plus
pendant une Résonance. Types : eclats {cents}, item {item,count}, loot_table {table}, xp {points,levels}, command {command}.

riddles.json : énigmes du Marché ("answers", accents et majuscules ignorés) et de l'Observatoire ("choices" puis
"sequence", les numéros commencent à 0, 8 au plus). La réponse n'est jamais envoyée au joueur.

Les fichiers sont relus au démarrage. Délais, vagues, autel, tempêtes et Résonance : section [city] de la
configuration serveur. La Cité s'active avec space.enabled et city.enabled.

---

FROZEN CITY (config/skyzer_beyond/city/)

quarters.json: rewards of each quarter. "first" on the first success, "repeat" afterwards, "resonance" on top during a
Resonance. Types: eclats {cents}, item {item,count}, loot_table {table}, xp {points,levels}, command {command}.

riddles.json: Market riddles ("answers", accents and case ignored) and Observatory riddles ("choices" then
"sequence", numbers start at 0, 8 at most). The answer is never sent to the player.

Files are read again on start. Delays, waves, altar, storms and Resonance: [city] section of the server config.
The City needs space.enabled and city.enabled.
