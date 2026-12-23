package io.github.odlaver.tepi

// Every setting, found by name
class Find : Page() {
    override fun build() = header(getString(R.string.find))
}
