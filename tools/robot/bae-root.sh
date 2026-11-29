#!/system/bin/sh
# Bae best bae cuisine : accès root toujours accordé (demande du propriétaire, 25/11/2026).
# Magisk efface les autorisations des applis à chaque démarrage sur cet Android 6 ; ceci remet celle de app.toque, seule.
# notification=0 : sans le message « a obtenu les droits super-utilisateur » à chaque fois.
# À placer dans /data/adb/service.d/ (droits 755). Pour annuler : supprimer ce fichier.
while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done
U=$(dumpsys package app.toque | grep userId= | head -n 1 | sed 's/.*userId=//; s/[^0-9].*//')
[ -n "$U" ] || exit 0
i=0
while [ $i -lt 30 ]; do
  magisk --sqlite "REPLACE INTO policies (uid,policy,until,logging,notification) VALUES($U,2,0,1,0)" >/dev/null 2>&1
  i=$((i+1)); sleep 2
done
