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
                "+262" -> "^\\+262[1-9][0-9]{8}".toRegex()
                "+269" -> "^\\+269[1-9][0-9]{8}".toRegex()
                "+508" -> "^\\+508[1-9][0-9]{8}".toRegex()
                "+590" -> "^\\+590[1-9][0-9]{8}".toRegex()
                "+594" -> "^\\+594[1-9][0-9]{8}".toRegex()
                "+596" -> "^\\+596[1-9][0-9]{8}".toRegex()
                "+681" -> "^\\+681[1-9][0-9]{8}".toRegex()
                "+687" -> "^\\+687[1-9][0-9]{8}".toRegex()
                "+689" -> "^\\+689[1-9][0-9]{8}".toRegex()
                else -> "".toRegex()
            }
        }
    }

}