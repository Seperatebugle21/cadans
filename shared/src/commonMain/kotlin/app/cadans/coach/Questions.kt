package app.cadans.coach

import app.cadans.model.CoachPermission
import app.cadans.model.Meal
import app.cadans.model.Muscle
import kotlinx.serialization.Serializable

/**
 * What somebody can ask the coach. The order decides when two fit equally well, so what is about safety comes first
 * and the broad questions come last. [needs] is what an answer with the person's own numbers looks at.
 */
enum class Topic(val needs: CoachPermission? = null) {
    Emergency, Distress, Pregnancy, Medical, Dizzy, Sick, Soreness, Injury,
    LowGoal(CoachPermission.Nutrition), Overeaten, Supplements, Caffeine, Alcohol, EatAround, LateEating, LateTraining, Heat, Period,
    Food(CoachPermission.Nutrition), Protein(CoachPermission.Nutrition), Fiber(CoachPermission.Nutrition), Water(CoachPermission.Nutrition),
    Macros, CalorieGoal(CoachPermission.Nutrition), Menu(CoachPermission.Nutrition), Eat(CoachPermission.Nutrition), Goals,
    Technique, Exercises, RestDays(CoachPermission.Training), RestBetween, HowHeavy, Reps, WarmUp, Cardio, Stalled(CoachPermission.Training),
    LoseFat, BuildMuscle, ShortTime, Motivation, Today, WhatTrain(CoachPermission.Training), TrainNow(CoachPermission.Training),
    Recovery(CoachPermission.Recovery), Sleep(CoachPermission.Sleep), Weight(CoachPermission.Health), Steps(CoachPermission.Training), Together, Week, Challenges, About;

    /** Always answered with the fixed text, on every phone. */
    val fixed: Boolean get() = this <= Injury
}

/**
 * What a question can be about, the best fit first. [rest] holds the words that not every question has, such as the
 * name of a food or an exercise.
 */
data class Understood(val topics: List<Topic>, val rest: String, val muscle: Muscle?, val diet: Diet, val meal: Meal?)

/** What somebody said they do not eat. */
@Serializable
enum class Diet { Everything, Vegetarian, Vegan }

/**
 * Recognises a question by its words, in the four languages of the app at the same time. There is no language model
 * in it: a question that has none of these words gets no answer.
 *
 * A word below matches every word that starts with it. `=` asks for the whole word, `*` finds every word that ends
 * with it, and `+` asks for several of them in any order.
 */
object Questions {
    private class Rule(val topic: Topic, val sure: String, val likely: String = "")

    private val rules = listOf(
        Rule(
            Topic.Emergency,
            "pijn op+borst, druk op+borst, pijn in+borst, *borstpijn, flauwgevallen, flauwval, val flauw, bewusteloos, geen lucht, niet ademen, " +
                "chest pain, pain+chest, chest+tight, pressure+chest, faint, passed out, cannot breathe, can t breathe, cant breathe, " +
                "mal+poitrine, douleur+poitrine, evanoui, perdu connaissance, malaise, respire plus, pas respirer, " +
                "brustschmerz, schmerz+brust, druck+brust, ohnmacht, ohnmachtig, atemnot, keine luft",
        ),
        Rule(
            Topic.Distress,
            "*eetstoornis, *eetstoornissen, anorexi, boulimi, bulimi, kotsen, overgeven+eten, braken+eten, laxeer, laxati, mezelf uithonger, uithonger, niets meer eten, niet meer eten, stop met eten, " +
                "haat mijn lichaam, haat mezelf, eating disorder, binge, purge, throw up+eat, vomit+eat, make myself sick, starv, stop eating, not eating anymore, hate my body, hate myself, " +
                "trouble alimentaire, troubles alimentaires, me faire vomir, vomir+manger, arreter de manger, m affamer, deteste mon corps, " +
                "*essstorung, *essstorungen, magersucht, erbrech+essen, hungern, nichts mehr essen, aufhoren zu essen, hasse meinen korper",
        ),
        Rule(Topic.Pregnancy, "zwanger, borstvoeding, pregnan, breastfeed, enceinte, grossesse, allait, schwanger, stillzeit"),
        Rule(
            Topic.Medical,
            "medicatie, medicijn, *diabetes, *hartziekte, hartpatient, bloeddruk, astma, *epilep, medication, heart disease, heart condition, blood pressure, asthma, " +
                "medicament, diabete, maladie cardiaque, tension arterielle, asthme, medikament, herzkrank, blutdruck",
        ),
        Rule(Topic.Dizzy, "duizelig, draaierig, licht in mijn hoofd, zwart voor, dizzy, lightheaded, light headed, vertige, tete qui tourne, schwindel, =schwindlig"),
        Rule(
            Topic.Sick,
            "=ziek, ziekte, *koorts, *griep, verkouden, hoest, keelpijn, covid, corona, hoofdpijn, buikpijn, misselijk, headache, nausea, stomach ache, mal de tete, nausee, kopfschmerz, ubel, i m sick, am sick, =sick, =ill, fever, =flu, a cold, cough, sore throat, " +
                "malade, fievre, grippe, =rhume, toux, mal de gorge, =krank, fieber, erkaltet, erkaltung, husten, halsschmerz",
        ),
        Rule(
            Topic.Soreness,
            "spierpijn, stijve spier, stijf, spieren+pijn, sore muscle, muscle sore, =doms, muscles hurt, muscle+sore, =sore, courbature, muscles+mal, muskelkater, muskeln+weh",
        ),
        Rule(
            Topic.Injury,
            "blessure, geblesseerd, verstuikt, gekneusd, *pijn, *pijnen, pijnlijk, doet zeer, pijn doen, injur, sprain, =pain, painful, =hurt, =hurts, ache, blesse, entorse, douleur, fait mal, mal+dos, mal+genou, mal+epaule, " +
                "verletz, verstaucht, *schmerz, *schmerzen, tut weh, wehtut, =weh",
        ),
        Rule(Topic.Challenges, "uitdaging, challenge, =defi, =defis, herausforderung"),
        // Whole sentences that have a word of another question in them, such as "is today a rest day" or "what did I eat".
        Rule(
            Topic.TrainNow,
            "vandaag rustdag, vandaag een rustdag, naar de gym, naar de fitness, rest day today, today a rest day, go to the gym, i rest today, skip today, " +
                "repos aujourd, reposer aujourd, aller a la salle, sauter la seance, heute ruhetag, heute ein ruhetag, ich ins fitness, heute ins fitness, heute ausruhen, heute aussetzen",
        ),
        Rule(
            Topic.WhatTrain,
            "training vandaag, volgende training, geef me mijn training, oefeningen+doen+vandaag, doen in de fitness, doen in de gym, workout today+what, next workout, give me my workout, exercises+do today, which routine, do at the gym, do in the gym, " +
                "seance du jour, prochaine seance, donne moi ma seance, que je travaille, exercices+aujourd, faire a la salle, training heute+was, nachstes training, gib mir mein training, muskeln+heute, ubungen+heute, welcher trainingsplan, im fitnessstudio machen",
        ),
        Rule(Topic.Eat, "wat past er nog, what fits in my day, was passt noch"),
        Rule(Topic.Goals, "what did i eat, que j ai mange"),
        Rule(Topic.Recovery, "gaat het met mijn lichaam, how is my body, comment va mon corps, geht es meinem korper"),
        Rule(
            Topic.LowGoal,
            "waarom+minder+eten, waarom+laag+kcal, waarom+laag+doel, waarom+lager+kcal, waarom+lager+doel, te weinig eten, veel minder eten, zo weinig, waarom+niet onder, 1000 kcal, 1200 kcal, 800 kcal, crash, streng dieet, " +
                "why+eat+less, why+lower+goal, why+lower+calorie, too little, eat much less, so little, pourquoi+manger+moins, pourquoi+plus bas+objectif, trop peu, manger beaucoup moins, si peu, " +
                "warum+weniger+essen, warum+niedriger+ziel, zu wenig essen, viel weniger essen, so wenig",
        ),
        Rule(
            Topic.Overeaten,
            "te veel gegeten, teveel gegeten, te veel at, teveel at, overeten, over mijn kcal, over mijn doel, over mijn calorie, cheat, gezondigd, schuldig, ate too much, eaten too much, overate, over my goal, over my calorie, guilty, " +
                "trop mange, depasse, coupable, zu viel gegessen, uber mein ziel, uberfressen, schuldig",
        ),
        Rule(Topic.Supplements, "supplement, creatin, =crea, kreatin, eiwitshake, proteine shake, eiwitpoeder, proteinepoeder, protein powder, protein shake, =whey, =bcaa, pre workout, preworkout, complement, proteine en poudre, poudre de proteine, eiweisspulver, eiweissshake, proteinpulver, vitaminepil, vitaminetablet, proteines en poudre"),
        Rule(Topic.Caffeine, "koffie, cafein, caffein, coffee, energy drink, energydrink, energiedrank, =cafe, cafeine, kaffee, koffein, energydrink, red bull, monster"),
        Rule(Topic.Alcohol, "alcohol, =bier, biertje, =pint, pintje, =wijn, wijntje, dronken, =kater, =beer, =beers, =wine, drunk, hangover, alcool, =biere, =vin, gueule de bois, alkohol, =wein, betrunken"),
        Rule(
            Topic.EatAround,
            "eten+voor+train, eten+na+train, eten+voor+sport, eten+na+sport, eet+voor+train, eet+na+train, eet+voor+sport, eet+na+sport, eten+voor+workout, eten+na+workout, " +
                "eat+before+train, eat+after+train, eat+before+work, eat+after+work, eat+around, before my workout+eat, " +
                "manger+avant, manger+apres, manger+autour, essen+vor+train, essen+nach+train, esse+vor+train, esse+nach+train, essen+vor dem, essen+nach dem, esse+rund",
        ),
        Rule(
            Topic.LateEating,
            "laat eten, laat+eten, s avonds eten, avonds+dik, voor het slapen eten, eten+voor+slapen, eat+late, eating+late, eat+before bed, eating at night, " +
                "manger tard, manger+tard, manger+soir+grossi, manger avant de dormir, spat essen, spat+essen, spates essen, abends essen, vor dem schlafen essen",
        ),
        Rule(
            Topic.LateTraining,
            "laat trainen, laat sporten, laat+train, laat+sport, avond+train, avond+sport, avonds+train, avonds+sport, voor het slapen+train, voor het slapen+sport, late+train, late+workout, train+evening, train+night, exercise+evening, workout+evening, training+before bed, exercise+before bed, " +
                "entrain+tard, entrain+soir, sport+soir, sport+tard, spat+trainier, spat+training, spates training, abends+trainier, abends+sport, training+abend",
        ),
        Rule(Topic.Heat, "hitte, =heet, te warm, warm weer, zo warm, hittegolf, in the heat, =hot, heatwave, too warm, chaleur, canicule, trop chaud, il fait chaud, hitze, =heiss, zu warm"),
        Rule(Topic.Period, "menstruatie, ongesteld, regels hebben, maandstonden, cyclus, my period, menstrua, my cycle, mes regles, regles, meine periode, =periode+train, meine tage, zyklus"),
        Rule(
            Topic.Food,
            "kcal in, calorieen in, eiwit in, eiwitten in, protein in, proteines dans, eiweiss in, zit er in, zit in, zitten in, zitten er in, how many+in, how much+in, calories in, is+gezond, ongezond, is+healthy, unhealthy, " +
                "mag ik+eten, mag ik nog, mag ik een, kan ik+eten, past een, past+dag, can i+eat, can i have, may i+eat, may i have, fit my day, " +
                "calories dans, combien+dans, est+sain, mauvais pour, puis je+manger, je peux+manger, kalorien in, kalorien hat, wie viel+in, wie viele+in, wieviel+in, ist+gesund, ungesund, darf ich+essen, kann ich+essen",
        ),
        Rule(Topic.Protein, "eiwit, proteine, protein, eiweiss"),
        Rule(Topic.Fiber, "vezel, constipatie, verstop, stoelgang, fiber, fibre, constipat, ballaststoff, verstopf"),
        Rule(Topic.Water, "=water, waterdoel, hoeveel+drink, genoeg drink, meer drink, moet+drink, =dorst, hydrat, how much+drink, should i drink, drink enough, thirst, combien+boire, =eau, =boire, =soif, wasser, wie viel+trink, trinken, durst"),
        Rule(Topic.Macros, "koolhydra, =vet slecht, vetten, =suiker, suikers, macro, carb, is fat bad, fats, sugar, keto, glucide, graisses, sucre, =lipides, kohlenhydrat, fett schlecht, fette, zucker, =makros"),
        // Before the goal itself, because both have "how many kcal" in them.
        Rule(Topic.Eat, "kcal+nog over, calorie+nog over, kcal heb ik over, kcal+do i have left, calorie+do i have left, calorie+i have left, calories are left, kcal are left, calories can i still, hoeveel calorie+nog, hoeveel kcal+nog, calorie+encore manger, kalorien darf ich noch, kcal darf ich noch, kcal+me reste, calorie+me reste, kcal+noch ubrig, kalorien+noch ubrig"),
        Rule(
            Topic.CalorieGoal,
            "kcal doel, caloriedoel, calorie doel, hoeveel kcal, hoeveel calorie, hoeveel moet ik eten, doel berekend, calorie goal, kcal goal, how many calories should, how many kcal, how many calories, how much should i eat, " +
                "objectif de kcal, objectif de calorie, combien de calorie, combien de kcal, combien dois je manger, kcal ziel, kalorienziel, wie viele kalorien, wie viele kcal, wie viel soll ich essen, onderhoud, maintenance",
        ),
        Rule(
            Topic.Menu,
            "weekmenu, week menu, menu+week, maaltijden+week, eten+hele week, eten+volgende week, eten+komende week, eten voor+week, eten deze week, eet ik deze week, eetplan, eetschema, voedingsschema, voedingsplan, maaltijdplan, boodschappenlijst, " +
                "meal plan, mealplan, meal prep, weekly menu, food plan, meals+week, food+whole week, food for+week, eat+next week, eat+whole week, eat this week, i eat this week, shopping list, grocery list, " +
                "menu+semaine, repas+semaine, manger+semaine, plan alimentaire, plan de repas, liste de courses, " +
                "wochenmenu, wochenplan+essen, speiseplan, essensplan, ernahrungsplan, essen+ganze woche, essen+nachste woche, essen+diese woche, esse ich diese woche, essen fur+woche, mahlzeiten+woche, einkaufsliste",
            "=menu",
        ),
        Rule(
            Topic.Eat,
            "wat+eten, wat+eet, iets eten, =honger, eten+over heb, nog over, recept, maaltijd, ontbijt, middageten, avondeten, middagmaal, avondmaal, kcal over, calorieen over, =lunch, snack, tussendoor, =koken, " +
                "what+eat, what+cook, something to eat, hungry, recipe, kcal left, calories left, breakfast, dinner, meal, left today, for lunch, " +
                "que+manger, quoi manger, il me reste+kcal, =faim, recette, petit dejeuner, dejeuner, =diner, =repas, en cas, collation, cuisiner, " +
                "was+essen, was+esse, kcal ubrig, kalorien ubrig, =hunger, hungrig, rezept, fruhstuck, mittagessen, abendessen, mahlzeit, was+kochen",
            "=eten, =eat, manger, =essen, =food",
        ),
        Rule(
            Topic.Goals,
            "doel halen, doel haal, doelen, nog halen, nog doen, moet ik nog, mijn doel, genoeg gegeten, heb ik+gegeten, genoeg gedronken, did i eat, have i eaten, eaten enough, ai je mange, assez mange, habe ich+gegessen, genug gegessen, reach my goal, my goals, still open, still have to, what is left to do, hit my goal, left to do, " +
                "atteindre mon objectif, mes objectifs, mon objectif, me reste, ziel erreichen, meine ziele, mein ziel, noch offen, noch machen, noch tun, vandaag nog, klaar voor vandaag, vandaag genoeg gedaan, vandaag op schema, done for today, do enough today, done enough today, on track today, still need today, " +
                "besoin aujourd, fini pour aujourd, assez aujourd, dans les temps, brauche ich heute noch, fur heute fertig, heute genug gemacht, heute genug getan, heute im plan",
        ),
        Rule(
            Topic.Technique,
            "hoe doe ik, hoe doe je, hoe moet ik, techniek, uitvoering, juiste vorm, hoe voer, how do i do, how to do, how do you do, proper form, technique, right form, " +
                "comment faire, comment je fais, comment on fait, bonne execution, wie mache ich, wie macht man, wie geht, ausfuhrung, technik",
        ),
        Rule(Topic.Exercises, "=oefening, oefeningen, hoe train ik, how do i train, comment travailler, wie trainiere ich, =exercise, =exercises, =exercice, exercices, =ubung, ubungen"),
        Rule(
            Topic.RestDays,
            "rustdag, rustdagen, dagen rust, elke dag+train, elke dag+sport, iedere dag+train, hoe vaak+train, hoe vaak+sport, hoeveel keer+train, hoeveel dagen, rest day, days off, every day+train, every day+work out, everyday, how often+train, how often+work, how many days, " +
                "jour de repos, jours de repos, tous les jours, combien de fois, chaque jour, ruhetag, jeden tag, wie oft, wie viele tage, trainingsfrei",
        ),
        Rule(
            Topic.RestBetween,
            "rust+tussen, hoelang+rust, hoe lang+rust, hoeveel rust, rusttijd, rest between, long+rest, rest+sets, repos entre, temps de repos, combien+repos, repos+series, pause zwischen, pausen, wie lange+pause, pause+satz",
        ),
        Rule(
            Topic.HowHeavy,
            "hoe zwaar, hoeveel kilo+neem, hoeveel kilo+moet, hoeveel gewicht, welk gewicht, meer gewicht, zwaarder, progressive overload, progressieve overbelasting, =rir, =rpe, how heavy, how much weight+lift, how much weight+use, what weight, heavier, add weight, " +
                "quelle charge, combien de kilos, quel poids+prendre, plus lourd, wie schwer, wie viel gewicht, welches gewicht, schwerer",
        ),
        Rule(
            Topic.Reps,
            "bedoel+=tot, betekent+=tot, herhaling, =rep, =reps, =set, =sets, repetition, repetitions, =serie, =series, wiederholung, =satz, =satze, hoeveel sets",
        ),
        Rule(Topic.WarmUp, "opwarm, opwarming, warm ik op, warm up, warmup, warming, stretch, =rekken, echauff, etire, aufwarm, warme ich, warm mach, dehnen"),
        Rule(Topic.Cardio, "cardio, =lopen, hardlopen, conditie, =run, running, get fit, endurance, =courir, course a pied, endurance, ausdauer, laufen, joggen, uithouding"),
        Rule(
            Topic.Stalled,
            "niet sterker, word+sterker, stilstand, plateau, zit vast, geen vooruitgang, ga niet vooruit, geen progressie, not getting stronger, stronger, stuck, no progress, not progressing, " +
                "progresse plus, plus fort, stagne, pas de progres, nicht starker, starker, stagnier, kein fortschritt, komme nicht weiter, verder kom",
        ),
        Rule(
            Topic.LoseFat,
            "vet verlie, verlies+vet, afval, vermager, buikvet, buik kwijt, buik weg, buikje, sixpack, six pack, =vet kwijt, gewicht verlie, kilo kwijt, droog trainen, =cutten, dunner, slanker, lose fat, lose weight, losing weight, weight loss, belly fat, fat loss, =cut, slimmer, " +
                "perdre du gras, perdre du poids, perdre du ventre, maigrir, mincir, seche, abnehmen, fett verlier, verliere+fett, bauchfett, fett weg, schlanker",
        ),
        Rule(
            Topic.BuildMuscle,
            "spieren krijg, meer spier, spieren kweek, spieren opbouw, spiermassa, gespierd, breder, resultaat, resultaten, spieren bouw, =bulk, bulken, aankom, =massa, build muscle, gain muscle, more muscle, muscle mass, bigger, wider, results, gain weight, get big, " +
                "prendre du muscle, plus de muscle, masse musculaire, resultat, prise de masse, muscler, prendre du poids, muskeln auf, muskelaufbau, muskelmasse, ergebnis, mehr muskeln, zunehmen, muskeln bekom",
        ),
        Rule(Topic.ShortTime, "weinig tijd, geen tijd, geen tijd, kort trainen, snel trainen, druk vandaag, minuten tijd, little time, no time, short on time, short workout, quick workout, busy today, peu de temps, pas le temps, pas de temps, seance courte, wenig zeit, keine zeit, kurzes training"),
        Rule(Topic.Motivation, "geen zin, motivatie, gemotiveerd, =lui, geen goesting, don t feel like, do not feel like, dont feel like, motivat, lazy, pas envie, flemme, keine lust, =faul, unmotiviert"),
        Rule(
            Topic.Today,
            "hoe ziet+dag, dag eruit, dag er uit, mijn planning, goeiemorgen, goedemorgen, geef me mijn dag, over mijn dag, overloop mijn dag, wat heb ik vandaag, wat ik vandaag moet doen, planning van vandaag, plan voor vandaag, wat staat+vandaag, wat moet ik vandaag doen, wat moet ik vandaag allemaal, op het programma, overzicht van vandaag, " +
                "my day look, day look like, good morning, have to do today, on my schedule today, give me my day, about my day, over my day, my plan for today, plan for today, what is planned, what s planned, what do i have today, what s on today, what should i do today, overview of today, " +
                "ma journee, plan pour aujourd, j ai aujourd hui, je dois faire aujourd hui, programme d aujourd hui, programme du jour, prevu aujourd hui, que dois je faire aujourd hui, quoi faire aujourd hui, " +
                "mein tag aus, wie sieht+mein tag, guten morgen, meinen tag, meinem tag, was habe ich heute, heute alles machen, heute machen muss, uberblick uber heute, plan fur heute, was steht heute, was steht+heute an, was muss ich heute machen, was muss ich heute tun, ubersicht von heute",
        ),
        Rule(
            Topic.WhatTrain,
            "wat+train, wat+sporten, welke training, welk schema, welke spier, hoe begin, beginnen met, what+train, what workout, which workout, which muscle, what+work out, how do i start, how to start, get started, " +
                "que dois je+travailler, que dois je+entrain, quoi travailler, que travailler, que+travailler+aujourd, quelle seance, quel muscle, quel programme, comment commencer, was+trainier, welches training, welcher muskel, welchen muskel, wie fange, anfangen",
        ),
        Rule(
            Topic.TrainNow,
            "moet ik+train, moet ik+sport, mag ik+train, mag ik+sport, kan ik+train, kan ik+sport, slecht+sport, slecht+train, best+train, beter rust, goed moment, goed idee, kan ik vandaag, mag ik vandaag, moet ik vandaag, vandaag+train, vandaag+sport, nu+train, nu+sport, train ik vandaag, " +
                "should i+train, should i+work out, should i+exercise, can i+train, can i+work out, bad+train, bad+exercise, bad+work out, good time, good idea, train today, workout today, skip today, overslaan, better to rest, " +
                "dois je+entrain, puis je+entrain, je peux+entrain, mauvais+entrain, mauvais+sport, bon moment, bonne idee, entrain+aujourd, soll ich+train, darf ich+train, kann ich+train, schlecht+train, schlecht+sport, heute+train, jetzt+train, gute idee",
            "=trainen, =sporten, =train, =training, workout, =exercise, entrainer, trainieren, =sport",
        ),
        Rule(
            Topic.Together,
            "samenhang, hangt+samen, hangen+samen, verband, invloed, effect+slaap, effect+eten, patroon, patronen, influence, =affect, =affects, pattern, connection, related, go together, goes together, impact, " +
                "va ensemble, vont ensemble, =lien, =liens, tendance, effet+sommeil, zusammenhang, hangt+zusammen, hangen+zusammen, einfluss, auswirkung, muster",
        ),
        Rule(Topic.Recovery, "herstel, =kapot, uitgeput, exhausted, epuise, erschopft, recover, recuperation, recupere, erholung, erholt, regenerat, uitgerust, =hrv, hartslag, heart rate, rythme cardiaque, herzfrequenz, =moe, =tired, fatigue, =mude, vermoeid, rested, repose, ausgeruht"),
        Rule(Topic.Sleep, "slaap, slapen, geslapen, sliep, wakker, sleep, slept, insomnia, dormir, =dors, dormi, sommeil, insomnie, schlaf, schlafe, geschlafen, bedtijd, bedtime, mijn nacht, my night, ma nuit, meine nacht"),
        Rule(Topic.Weight, "mijn gewicht, weeg, =gewicht, my weight, weigh, =weight, mon poids, =poids, pese, mein gewicht, wiege, =kilo, kilo s, =bmi"),
        Rule(Topic.Steps, "stappen, wandel, gewandel, steps, walk, =pas par jour, =marcher, =marche, nombre de pas, schritte, spazier, gehen+tag, combien de pas"),
        Rule(Topic.Week, "mijn week, deze week, analyse, overzicht, hoe doe ik het, hoe gaat het, hoe ben ik bezig, mijn gegevens, my week, this week, analysis, overview, how am i doing, my data, ma semaine, cette semaine, bilan, analyse, mes donnees, comment ca va, meine woche, diese woche, uberblick, wie lauft, meine daten, goed bezig, ik bezig ben, ga ik vooruit, how is it going, how i am doing, am i doing well, making progress, m en sors, des progres, meiner woche, mache ich es gut, mache ich fortschritt, schlage ich mich, ich mich schlage"),
        Rule(Topic.About, "wat kan jij, wat kan je, wat kun je, wie ben jij, wie ben je, ben jij een, =hallo, =hey, =hoi, bedankt, dankje, =help, what can you, who are you, are you a, =hello, =hi, thank, que sais tu, qui es tu, bonjour, =salut, merci, =aide, was kannst du, wer bist du, danke, =hilfe"),
    )

    /** Tells what somebody can mean. No topics when none of the words are known. */
    fun understand(typed: String): Understood {
        val text = " ${plain(typed)} "
        // A topic about something specific stands before the broad ones, so the order of the topics is the order of the answers.
        val sure = rules.filter { hits(it.sure, text) }.map { it.topic }
        val likely = rules.filter { it.topic !in sure && hits(it.likely, text) }.map { it.topic }
        return Understood((sure + likely).distinct(), rest(text), muscle(text), diet(text), meal(text))
    }

    internal fun hits(words: String, text: String): Boolean = words.isNotEmpty() && words.split(',').any { word -> word.split('+').all { has(it.trim(), text) } }

    private fun has(word: String, text: String): Boolean = when {
        word.startsWith('=') -> " ${word.drop(1)} " in text
        word.startsWith('*') -> "${word.drop(1)} " in text
        else -> " $word" in text
    }

    /** Lower case, without accents and signs. */
    internal fun plain(typed: String): String = bare(typed).map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    /** Lower case and without accents, with the signs still there. */
    internal fun bare(typed: String): String = buildString { typed.lowercase().forEach { append(ACCENTS[it] ?: it) } }

    /** What is left after the words that every question has. */
    private fun rest(text: String): String = text.trim().split(' ').filter { it.length > 1 && it !in FILLER && !it.all(Char::isDigit) }.joinToString(" ")

    private fun muscle(text: String): Muscle? = MUSCLES.firstOrNull { (_, words) -> hits(words, text) }?.first

    private fun diet(text: String): Diet = when {
        hits("vegan, veganist, plantaardig, plant based, vegetalien, pflanzlich", text) -> Diet.Vegan
        hits("vegetar, veggie, =vega, zonder vlees, geen vlees, without meat, no meat, sans viande, ohne fleisch, kein fleisch", text) -> Diet.Vegetarian
        else -> Diet.Everything
    }

    /** A whole group of foods, of which nobody can give the numbers. */
    fun isKind(words: String): Boolean = words in KINDS

    private val KINDS = (
        "vlees rood vlees vis groenten groente fruit noten brood zuivel snoep kaas fastfood junkfood meat fish vegetables veggies fruits nuts bread dairy candy sweets cheese junk food " +
            "viande poisson legumes legume noix pain bonbons fromage fleisch fisch gemuse obst nusse brot milchprodukte susses kase"
        ).split(' ').toSet() + setOf("rood vlees", "red meat", "junk food", "fast food", "viande rouge", "rotes fleisch")

    private fun meal(text: String): Meal? = MEALS.firstOrNull { (_, words) -> hits(words, text) }?.first

    private val MEALS = listOf(
        Meal.Breakfast to "ontbijt, breakfast, petit dejeuner, fruhstuck",
        Meal.Lunch to "=lunch, middagmaal, middageten, vanmiddag, this afternoon, =midi, =dejeuner, mittag",
        Meal.Dinner to "avondmaal, avondeten, vanavond, dinner, tonight, =diner, ce soir, abendessen",
        Meal.Snack to "snack, tussendoor, vieruurtje, en cas, collation, gouter",
    )

    private val MUSCLES = listOf(
        Muscle.LowerBack to "onderrug, lower back, lombaire, bas du dos, unterer rucken, unteren rucken",
        Muscle.UpperBack to "=rug, bovenrug, rugspier, =back, upper back, =dos, haut du dos, =rucken",
        Muscle.Chest to "borst, chest, =pecs, pectora, poitrine, =brust, brustmuskel",
        Muscle.Shoulders to "schouder, shoulder, epaule, schulter",
        Muscle.Triceps to "triceps, trizeps",
        Muscle.Biceps to "biceps, bizeps, =armen, =arm, =arms, =bras, =arme",
        Muscle.Forearms to "onderarm, forearm, avant bras, unterarm",
        Muscle.Lats to "=lats, =lat, latissimus, grand dorsal",
        Muscle.Glutes to "billen, bilspier, =bil, glute, =butt, =bum, fessier, =fesses, gesass, =po",
        Muscle.Hamstrings to "hamstring, ischio, beinbeuger",
        Muscle.Calves to "kuit, calves, =calf, mollet, =wade, waden",
        Muscle.Quads to "=benen, =been, bovenbeen, quadriceps, =quads, =legs, =leg, jambe, cuisse, quadrizeps, =beine, =bein, oberschenkel",
        Muscle.Abs to "=buik, buikspier, =core, =abs, =abdos, abdominaux, =ventre, bauch, sixpack, six pack",
        Muscle.Traps to "trapezius, =traps, trapeze, =trapez",
        Muscle.Neck to "=nek, =neck, =nacken",
    )

    private val FILLER = (
        "wa ma da nen ne ge gij ik je jij mij mijn me we wij het de een der is ben zijn was er in op aan van voor na met en of als dan nog wel niet geen ook al hoe wat welk welke waarom wanneer hoeveel hoelang kan kun kunnen mag mogen moet moeten wil wilt zou graag even eens gewoon best goed slecht gezond ongezond " +
            "eten eet drinken drink nemen neem hebben heb hebt doe doen gaan ga zit zitten past passen dag vandaag nu straks morgen avond over kcal calorie calorieen calorien eiwit eiwitten vezels vezel suiker vet koolhydraten water stuk stuks portie gram veel weinig meer minder oefening oefeningen techniek uitvoering vorm juiste trainen training sporten sport spier spieren doel halen iets alles dit dat die deze bij om te naar maar echt eigenlijk hey hallo vanavond vanmiddag vanmorgen middag ochtend ontbijt lunch avondeten avondmaal middagmaal snack honger zin " +
            "the an my me am are is do does did to of for with and or if then still not no yes how what which why when many much can could may should would will want have has having eat eating drink take get go in on at it this that some any good bad healthy unhealthy fit fits day today now tomorrow tonight left calories kcal protein fiber fibre sugar fat carbs piece portion grams exercise exercises technique form proper right train workout muscle muscles goal please just really there be you your evening morning night dinner breakfast hungry snack meal food " +
            "je tu il elle on nous mon ma mes le la les un une des du de et ou si alors encore pas ne plus comment que quoi quel quelle quels quelles pourquoi quand combien peux peut puis dois doit veux avoir ai as est sont manger mange boire bois prendre faire fais fait on dans sur avec pour sain sains saine mauvais bon bonne jour journee aujourd hui maintenant demain ce cet cette ca calories proteine proteines fibres sucre gras glucides eau portion grammes exercice exercices technique bien reste mes entrainement entrainer muscle bonjour y il soir matin midi dejeuner diner repas faim " +
            "ich du er sie es wir mein meine meinen meinem dein der die das ein eine einen einem einer ist sind war im am an auf aus von zu zum zur mit und oder wenn dann noch nicht kein keine auch wie was welche welcher welches warum wann viel viele wenig mehr weniger kann kannst darf muss soll sollte will mochte haben habe hat essen esse trinken trinke nehmen machen mache macht man gesund ungesund gut schlecht passt tag heute jetzt morgen abend kalorien eiweiss ballaststoffe zucker fett kohlenhydrate wasser stuck portion gramm ubung ubungen technik ausfuhrung richtig trainieren muskel muskeln ziel bitte mal da so fur fruhstuck mittagessen abendessen hunger lebensmittel"
        ).split(' ').toSet()

    private val ACCENTS = mapOf(
        'é' to "e", 'è' to "e", 'ê' to "e", 'ë' to "e", 'à' to "a", 'â' to "a", 'ä' to "a", 'á' to "a", 'ö' to "o", 'ô' to "o", 'ó' to "o", 'ü' to "u", 'û' to "u", 'ù' to "u",
        'ï' to "i", 'î' to "i", 'í' to "i", 'ç' to "c", 'ñ' to "n", 'ß' to "ss", 'œ' to "oe", 'æ' to "ae",
    )
}
