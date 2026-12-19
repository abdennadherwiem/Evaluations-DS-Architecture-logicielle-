#!/usr/bin/env bash
# UniShop v4 - construit les 4 WAR des microservices et les deploie dans Tomcat.
# (equivalent Linux/macOS de build_and_deploy.bat)
set -e
cd "$(dirname "$0")"
: "${CATALINA_HOME:?CATALINA_HOME non defini}"
WEBAPPS="${CATALINA_BASE:-$CATALINA_HOME}/webapps"
SERVLET="$CATALINA_HOME/lib/servlet-api.jar"
echo "CATALINA_HOME = $CATALINA_HOME"
rm -rf target; mkdir -p target
construire() {   # 1:dossier 2:nom du war 3:jars a inclure (motif)
  local d=$1 war=$2 jars=$3 out=target/$1/WEB-INF/classes
  mkdir -p "$out" "target/$d/WEB-INF/lib"
  javac -encoding UTF-8 -nowarn -cp "$SERVLET:lib/*" -d "$out" $(find commun/src/main/java "$d/src/main/java" -name '*.java')
  [ -d "$d/src/main/resources" ] && cp -r "$d/src/main/resources/." "$out/"
  [ -d "$d/src/main/webapp" ] && cp -r "$d/src/main/webapp/." "target/$d/"
  for j in $jars; do cp lib/$j target/$d/WEB-INF/lib/; done
  (cd "target/$d" && jar cf "../$war.war" .)
  printf "      %-22s %3d classes  %8d octets\n" "$war.war" "$(find "$out" -name '*.class' | wc -l)" "$(stat -c %s target/$war.war)"
}
echo "[1/2] Compilation et construction des WAR..."
construire catalogue-service    catalogue-service    "mysql-connector-j-*.jar"
construire commande-service     commande-service     "mysql-connector-j-*.jar"
construire notification-service notification-service "jakarta.mail-api-*.jar angus-mail-*.jar jakarta.activation-api-*.jar angus-activation-*.jar"
construire api-gateway          unishop-v4           ""
echo "[2/2] Deploiement dans $WEBAPPS ..."
for w in catalogue-service commande-service notification-service unishop-v4; do
  rm -rf "$WEBAPPS/$w"; cp "target/$w.war" "$WEBAPPS/"
  echo "      $w.war -> /$w"
done
echo
echo "[OK] 4 microservices deployes."
echo "     Site web (via api-gateway) : http://localhost:8586/unishop-v4/produits"
echo "     Etat des services          : http://localhost:8586/unishop-v4/etat"
echo "     API (point d'entree unique): http://localhost:8586/unishop-v4/api/health"
