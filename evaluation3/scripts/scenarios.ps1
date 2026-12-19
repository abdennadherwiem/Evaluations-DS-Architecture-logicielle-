# =============================================================================
#  UniShop - Evaluation 3 : demonstration de l'orchestration de bout en bout
#  Prerequis : UniShopV2 sur Tomcat (MySQL demarre) + orchestrateur lance (lancer.bat).
#  Chaque scenario demarre le processus par la facade REST, puis lit son etat.
#  Attention : les commandes confirmees sont reellement enregistrees dans MySQL.
# =============================================================================
param(
    [string]$Orchestrateur = "http://localhost:8080",
    [string]$UniShop = "http://localhost:8586/UniShopV2/api"
)
$ErrorActionPreference = "Stop"

function Demarrer($nom, $email, $produitId, $quantite) {
    $json = @{ nom = $nom; email = $email; produitId = $produitId; quantite = $quantite } | ConvertTo-Json
    $octets = [Text.Encoding]::UTF8.GetBytes($json)
    return Invoke-RestMethod -Method Post -Uri "$Orchestrateur/orchestration/commandes" `
        -ContentType "application/json; charset=utf-8" -Body $octets
}

function Attendre($id) {
    for ($i = 0; $i -lt 40; $i++) {
        $e = Invoke-RestMethod -Uri "$Orchestrateur/orchestration/commandes/$id"
        if ($e.etat -eq "TERMINE" -or $e.tacheEnAttente -or $e.incidents) { return $e }
        Start-Sleep -Milliseconds 500
    }
    return $e
}

function Afficher($titre, $e) {
    Write-Host ""
    Write-Host "=== $titre ===" -ForegroundColor Cyan
    Write-Host ("  instance  : {0} ({1})" -f $e.processInstanceId, $e.businessKey)
    Write-Host ("  etat      : {0}" -f $e.etat)
    $etapes = ($e.etapes | ForEach-Object { ($_.etape -replace "\s+", " ") }) -join "  ->  "
    Write-Host ("  etapes    : {0}" -f $etapes)
    if ($e.tacheEnAttente) { Write-Host ("  en attente: {0} (assignee {1})" -f ($e.tacheEnAttente.nom -replace "\s+", " "), $e.tacheEnAttente.assignee) -ForegroundColor Yellow }
    if ($e.incidents) { Write-Host ("  incidents : {0}" -f ($e.incidents -join " | ")) -ForegroundColor Red }
    if ($e.variables.resultat) { Write-Host ("  resultat  : {0}" -f $e.variables.resultat) -ForegroundColor Green }
    if ($e.variables.messageClient) { Write-Host ("  message   : {0}" -f $e.variables.messageClient) }
}

function Valider($e, [bool]$approuvee, $commentaire) {
    $corps = @{ variables = @{
        approuvee   = @{ value = $approuvee; type = "Boolean" }
        commentaire = @{ value = $commentaire; type = "String" } } } | ConvertTo-Json -Depth 5
    Invoke-RestMethod -Method Post -Uri ("$Orchestrateur/engine-rest/task/{0}/complete" -f $e.tacheEnAttente.id) `
        -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($corps)) | Out-Null
}

Write-Host "Service UniShop : $UniShop"
$sante = Invoke-RestMethod -Uri "$UniShop/health"
Write-Host ("  health -> {0}, stockage {1}" -f $sante.status, $sante.stockage)
try {
    $defs = Invoke-RestMethod -Uri "$Orchestrateur/engine-rest/process-definition?key=traitementCommandeUniShop&latestVersion=true"
} catch {
    Write-Host ""
    Write-Host "[ERREUR] L'orchestrateur Camunda ne repond pas sur $Orchestrateur" -ForegroundColor Red
    Write-Host "  1. Lancez d'abord lancer.bat dans une autre fenetre et laissez-la ouverte."
    Write-Host "  2. Attendez la ligne 'Started OrchestrateurApplication' (1er lancement : plusieurs minutes)."
    Write-Host "  3. Relancez scenarios.bat."
    exit 1
}
Write-Host ("Processus deploye dans Camunda : {0} (version {1})" -f $defs[0].name, $defs[0].version)

$e = Attendre (Demarrer "Amina Ben Ali" "amina@exemple.tn" 2 3).processInstanceId
Afficher "1. Petite commande (3 souris) : confirmee sans validation" $e

$e = Attendre (Demarrer "Karim Trabelsi" "karim@exemple.tn" 99 1).processInstanceId
Afficher "2. Produit inexistant (99)" $e

$e = Attendre (Demarrer "Karim Trabelsi" "karim@exemple.tn" 2 9999).processInstanceId
Afficher "3. Stock insuffisant (9999 souris)" $e

$e = Attendre (Demarrer "Sami Gharbi" "sami@exemple.tn" 1 1).processInstanceId
Afficher "4a. Montant eleve (1 ordinateur) : attend la validation de john" $e
Valider $e $true "OK"
$e = Attendre $e.processInstanceId
Afficher "4b. ... approuvee par john : commande creee" $e

$e = Attendre (Demarrer "Sami Gharbi" "sami@exemple.tn" 1 2).processInstanceId
Valider $e $false "Montant a confirmer par telephone"
$e = Attendre $e.processInstanceId
Afficher "5. Montant eleve (2 ordinateurs) refuse par john" $e

$e = Attendre (Demarrer "Lina Mansour" "pas-un-email" 4 1).processInstanceId
Afficher "6. E-mail invalide : rejetee par UniShop (400)" $e

Write-Host ""
Write-Host "Voir les instances dans Cockpit : $Orchestrateur/camunda/app/cockpit/default/#/processes" -ForegroundColor Cyan
