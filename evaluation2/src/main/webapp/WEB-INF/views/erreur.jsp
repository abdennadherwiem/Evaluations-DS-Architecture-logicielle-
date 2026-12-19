<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %><%@ page import="static tn.unishop.web.Html.esc" %><% String ctx = request.getContextPath(); %>
<!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop - Erreur</title><link rel="stylesheet" href="<%= ctx %>/assets/style.css"></head><body>
<header><a class="brand" href="<%= ctx %>/produits">UniShop</a><nav><a href="<%= ctx %>/produits">Catalogue</a><a href="<%= ctx %>/api/produits">API REST</a></nav></header>
<main><section class="detail"><h1>Erreur <%= request.getAttribute("jakarta.servlet.error.status_code") %></h1>
<div class="error"><%= esc(request.getAttribute("jakarta.servlet.error.message")) %></div>
<a class="button" href="<%= ctx %>/produits">Retour au catalogue</a></section></main></body></html>
