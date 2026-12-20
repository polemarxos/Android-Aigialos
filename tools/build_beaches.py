import json,math,re
import sys
o=json.load(open(sys.argv[1] if len(sys.argv)>1 else 'matched.json'))
PE={'ΑΙΤΩΛΟΑΚΑΡΝΑΝΙΑΣ':('Αιτωλοακαρνανία','Aetolia-Acarnania'),'ΑΝΔΡΟΥ':('Άνδρος','Andros'),'ΑΡΓΟΛΙΔΑΣ':('Αργολίδα','Argolida'),'ΑΡΚΑΔΙΑΣ':('Αρκαδία','Arcadia'),'ΑΤΤΙΚΗΣ':('Αττική','Attica'),'ΑΧΑΪΑΣ':('Αχαΐα','Achaea'),'ΒΟΙΩΤΙΑΣ':('Βοιωτία','Boeotia'),'ΕΒΡΟY':('Έβρος','Evros'),'ΕΥΒΟΙΑΣ':('Εύβοια','Euboea'),'ΖΑΚΥΝΘΟΥ':('Ζάκυνθος','Zakynthos'),'ΗΛΕΙΑΣ':('Ηλεία','Elis'),'ΗΡΑΚΛΕΙΟΥ':('Ηράκλειο','Heraklion'),'ΘΑΣΟΥ':('Θάσος','Thasos'),'ΘΕΣΣΑΛΟΝΙΚΗΣ':('Θεσσαλονίκη','Thessaloniki'),'ΘΗΡΑΣ':('Θήρα','Thira'),'ΙΘΑΚΗΣ':('Ιθάκη','Ithaca'),'ΚΑΒΑΛΑΣ':('Καβάλα','Kavala'),'ΚΕΑΣ-ΚΥΘΝΟΥ':('Κέα-Κύθνος','Kea-Kythnos'),'ΚΕΡΚΥΡΑΣ':('Κέρκυρα','Corfu'),'ΚΕΦΑΛΟΝΙΑΣ':('Κεφαλονιά','Kefalonia'),'ΚΟΡΙΝΘΙΑΣ':('Κορινθία','Corinthia'),'ΚΩ':('Κως','Kos'),'ΛΑΚΩΝΙΑΣ':('Λακωνία','Laconia'),'ΛΑΡΙΣΑΣ':('Λάρισα','Larissa'),'ΛΑΣΙΘΙΟΥ':('Λασίθι','Lasithi'),'ΛΕΣΒΟΥ':('Λέσβος','Lesbos'),'ΛΕΥΚΑΔΑΣ':('Λευκάδα','Lefkada'),'ΛΗΜΝΟΥ':('Λήμνος','Lemnos'),'ΜΑΓΝΗΣΙΑΣ':('Μαγνησία','Magnesia'),'ΜΕΣΣΗΝΙΑΣ':('Μεσσηνία','Messinia'),'ΜΗΛΟΥ':('Μήλος','Milos'),'ΝΑΞΟΥ':('Νάξος','Naxos'),'ΞΑΝΘΗΣ':('Ξάνθη','Xanthi'),'ΠΙΕΡΙΑΣ':('Πιερία','Pieria'),'ΠΡΕΒΕΖΑΣ':('Πρέβεζα','Preveza'),'ΡΕΘΥΜΝΟΥ':('Ρέθυμνο','Rethymno'),'ΡΟΔΟΠΗΣ':('Ροδόπη','Rhodope'),'ΡΟΔΟΥ':('Ρόδος','Rhodes'),'ΣΑΜΟΥ':('Σάμος','Samos'),'ΣΠΟΡΑΔΩΝ':('Σποράδες','Sporades'),'ΣΥΡΟΥ':('Σύρος','Syros'),'ΦΘΙΩΤΙΔΑΣ':('Φθιώτιδα','Phthiotis'),'ΦΩΚΙΔΑΣ':('Φωκίδα','Phocis'),'ΧΑΛΚΙΔΙΚΗΣ':('Χαλκιδική','Chalkidiki'),'ΧΑΝΙΩΝ':('Χανιά','Chania'),'ΧΙΟΥ':('Χίος','Chios')}
EL_FIX={'Mentoussi':'Μεντούσι','Kavros/Pepper sea club hotel':'Καβρός/Pepper Sea Club Hotel','Chavania 2':'Χαβάνια 2','Glicorisa':'Γλυκόρισα'}
def d(a,b): return math.hypot(a['lat']-b['lat'],(a['lon']-b['lon'])*0.8)
for x in o:
    if not x['pe']:
        n=min([y for y in o if y['pe'] and y['body']==x['body']] or [y for y in o if y['pe']],key=lambda y:d(x,y))
        x['pe']=n['pe']; x['dm']=n['dm']
    if not x['el']: x['el']=EL_FIX[x['en']]
# The FEE register has a few wrong positions (another place with the same name, or lon = lat).
FIX={'BF19204':(37.9628,23.1400),'BF18985':(39.0171,26.5707),'BF17200':(38.58754,25.93729),
     'BF6485':(39.0350,20.7000),'BF5964':(40.3300,23.9150)}
for x in o:
    if x['id'] in FIX: x['lat'],x['lon']=FIX[x['id']]
out=[]
for x in sorted(o,key=lambda x:(PE[x['pe']][0],x['el'])):
    dm=re.sub(r'^Δήμο[υς]\s+','',x['dm']).replace(' – ','-').strip()
    out.append({'id':x['id'],'el':x['el'].strip(),'en':x['en'].strip(),'dm':dm,'dmEn':x['body'].title(),'pe':PE[x['pe']][0],'peEn':PE[x['pe']][1],'lat':round(x['lat'],5),'lon':round(x['lon'],5)})
json.dump({'year':2026,'beaches':out},open(sys.argv[2] if len(sys.argv)>2 else 'app/src/main/assets/beaches.json','w'),ensure_ascii=False,separators=(',',':'))
print(len(out),out[0],out[300])
