package com.anbu46.moneymanager

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

/** Simple income/expense tracker. Data is stored locally in SharedPreferences. */
class MainActivity : AppCompatActivity() {

    data class Transaction(val title: String, val amount: Double, val isIncome: Boolean)

    private val transactions = mutableListOf<Transaction>()
    private lateinit var adapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        loadTransactions()

        val listView = findViewById<ListView>(R.id.transactionList)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        listView.adapter = adapter

        findViewById<Button>(R.id.addIncomeButton).setOnClickListener { addTransaction(isIncome = true) }
        findViewById<Button>(R.id.addExpenseButton).setOnClickListener { addTransaction(isIncome = false) }

        // Long-press a row to delete it.
        listView.setOnItemLongClickListener { _, _, position, _ ->
            transactions.removeAt(position)
            saveTransactions()
            refreshUi()
            true
        }

        refreshUi()
    }

    private fun addTransaction(isIncome: Boolean) {
        val titleInput = findViewById<EditText>(R.id.titleInput)
        val amountInput = findViewById<EditText>(R.id.amountInput)
        val title = titleInput.text.toString().trim()
        val amount = amountInput.text.toString().toDoubleOrNull()

        if (title.isEmpty() || amount == null || amount <= 0) {
            Toast.makeText(this, "Enter a title and a valid amount", Toast.LENGTH_SHORT).show()
            return
        }

        transactions.add(0, Transaction(title, amount, isIncome))
        saveTransactions()
        titleInput.text.clear()
        amountInput.text.clear()
        refreshUi()
    }

    private fun refreshUi() {
        val income = transactions.filter { it.isIncome }.sumOf { it.amount }
        val expenses = transactions.filter { !it.isIncome }.sumOf { it.amount }
        val balance = income - expenses

        findViewById<TextView>(R.id.balanceText).text = "Balance: ₹${format(balance)}"
        findViewById<TextView>(R.id.summaryText).text =
            "Income: ₹${format(income)}  •  Expenses: ₹${format(expenses)}"

        adapter.clear()
        adapter.addAll(transactions.map {
            val sign = if (it.isIncome) "+" else "-"
            "$sign ₹${format(it.amount)}  •  ${it.title}"
        })
        adapter.notifyDataSetChanged()
    }

    private fun format(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(value)

    private fun saveTransactions() {
        val array = JSONArray()
        transactions.forEach {
            array.put(JSONObject().apply {
                put("title", it.title)
                put("amount", it.amount)
                put("isIncome", it.isIncome)
            })
        }
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    private fun loadTransactions() {
        val raw = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        val array = JSONArray(raw)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            transactions.add(
                Transaction(obj.getString("title"), obj.getDouble("amount"), obj.getBoolean("isIncome"))
            )
        }
    }

    companion object {
        private const val PREFS = "money_manager"
        private const val KEY = "transactions"
    }
}
