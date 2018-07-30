package fr.jnda.android.flashalert.tools

/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 30/07/18
 *
 *
 */
class RegexHelper {

    companion object {
        fun getRegex(prefix :String) : Regex{
            return when(prefix){
                "+33" -> "^\\+33[1-9][0-9]{8}".toRegex() // France
                "+44" -> "^((\\(?0\\d{4}\\)?\\d{3}\\d{3})|(\\(?0\\d{3}\\)?\\d{3}\\d{4})|(\\(?0\\d{2}\\)?\\d{4}\\d{4}))(\\#(\\d{4}|\\d{3}))?\$".toRegex() // Royaume Uni
                "+49" -> "pout".toRegex() // Allemagne
                "+32" -> "pout".toRegex() // Belgique
                else -> "".toRegex()
            }
        }
    }

}