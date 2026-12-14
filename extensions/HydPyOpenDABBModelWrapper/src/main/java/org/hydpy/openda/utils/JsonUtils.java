/**
 * Copyright (c) 2021 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.utils;

import java.util.Map;
import java.util.Properties;

import org.eclipse.collections.api.factory.primitive.DoubleLists;
import org.eclipse.collections.api.list.primitive.MutableDoubleList;
import org.json.JSONArray;
import org.json.JSONObject;
import org.openda.interfaces.IArray;
import org.openda.utils.Array;

/**
 * Utlities for parsing from/to json values.
 *
 * @author Gernot Belger
 */
public final class JsonUtils
{
  private static final String JSON_NAN = "NaN";

  private static final String JSON_POSITIVE_INFINITY = "Infinity";

  private static final String JSON_NEGATIVE_INFINITY = "-Infinity";

  private static Object toJsonFromDouble( final double value )
  {
    if( Double.isNaN( value ) )
      return JSON_NAN;

    if( value == Double.POSITIVE_INFINITY )
      return JSON_POSITIVE_INFINITY;

    if( value == Double.NEGATIVE_INFINITY )
      return JSON_NEGATIVE_INFINITY;

    return value;
  }

  private static double toDoubleFromJson( final Object jsonValue )
  {
    if( jsonValue instanceof Number )
      return ((Number)jsonValue).doubleValue();

    if( jsonValue instanceof String )
    {
      if( JSON_NAN.equals( jsonValue ) )
        return Double.NaN;

      if( JSON_POSITIVE_INFINITY.equals( jsonValue ) )
        return Double.POSITIVE_INFINITY;

      if( JSON_NEGATIVE_INFINITY.equals( jsonValue ) )
        return Double.NEGATIVE_INFINITY;
    }

    throw new IllegalStateException( String.format( "Numeric array contains unexpected value: %s", jsonValue ) );
  }

  public static String[] fromJsonAsStringArray( final Object jsonValue )
  {
    if( jsonValue instanceof JSONArray )
    {
      final JSONArray jsonArray = (JSONArray)jsonValue;

      final String[] values = new String[jsonArray.length()];

      // TODO: maybe handle json cast error?
      for( int i = 0; i < jsonArray.length(); i++ )
        values[i] = jsonArray.getString( i );

      return values;
    }

    if( jsonValue instanceof String )
      return new String[] { (String)jsonValue };

    throw new RuntimeException( String.format( "Unexpected response from HydPy-Server (should be a json array): %s", jsonValue ) );
  }

  /**
   * Read a (potentially multi dimensional) {@link JSONArray} into an {@link IArray}.
   */
  public static IArray fromJsonAsNumericArray( final Object json )
  {
    final int[] dimensions = determineArrayDimension( json );
    int length = dimensions[0];
    for( int i = 1; i < dimensions.length; i++ )
      length *= dimensions[i];

    final MutableDoubleList values = DoubleLists.mutable.withInitialCapacity( length );

    fillAppend( values, (JSONArray)json );

    if( values.size() != length )
      throw new IllegalStateException( "Unexpected size of json array" );

    final double[] array = values.toArray();

    return new Array( array, dimensions, false );
  }

  private static void fillAppend( final MutableDoubleList values, final JSONArray array )
  {
    final int length = array.length();
    for( int i = 0; i < length; i++ )
    {
      final Object object = array.get( i );
      if( object instanceof JSONArray )
        fillAppend( values, (JSONArray)object );
      else
        values.add( toDoubleFromJson( object ) );
    }
  }

  private static int[] determineArrayDimension( final Object json )
  {
    final int maxDimension = 20;
    final int[] proto = new int[maxDimension];

    int currentRank = 0;
    Object currentValue = json;
    while( true )
    {
      if( currentValue instanceof JSONArray )
      {
        final JSONArray array = (JSONArray)currentValue;
        proto[currentRank] = array.length();

        currentRank++;

        if( array.length() == 0 )
        {
          // FIXME: what to do?! we assume for now, this is the innermost level
          final int[] dimensions = new int[currentRank];
          System.arraycopy( proto, 0, dimensions, 0, currentRank );
          return dimensions;
        }
        else
        {
          currentValue = array.get( 0 );
          continue;
        }
      }
      else
      {
        /* provoke exception if it is not numeric */
        toDoubleFromJson( currentValue );

        /* stop here */
        final int[] dimensions = new int[currentRank];
        System.arraycopy( proto, 0, dimensions, 0, currentRank );
        return dimensions;
      }
    }
  }

  /**
   * Convert a (potentially multidimensional) {@link IArray} to a {@link JSONArray}.
   */
  public static JSONArray toJsonArray( final IArray array )
  {
    final JSONArray output = new JSONArray();
    fillJsonArray( array, 0, 0, output );
    return output;
  }

  private static int fillJsonArray( final IArray array, final int level, final int startIndex, final JSONArray output )
  {
    int index = startIndex;
    final int[] dimensions = array.getDimensions();
    final int k = dimensions.length;

    for( int i = 0; i < dimensions[level]; i++ )
    {
      if( level == k - 1 )
      {
        final double value = array.getValueAsDouble( index );
        output.put( toJsonFromDouble( value ) );
        index++;
      }
      else
      {
        index = fillJsonArray( array, level + 1, index, output );
      }
    }

    return index;
  }

  /**
   * Converts a json value to {@link Properties}, assuming given <code>value</code> is a {@link JSONObject}. Returns an empty {@link Properties}, if anything goes wrong.
   */
  public static Properties fromJsonAsProperties( final Object value )
  {
    final Properties properties = new Properties();

    if( value == null )
      return properties;

    if( value instanceof JSONObject )
    {
      final JSONObject json = (JSONObject)value;
      final Map<String, Object> map = json.toMap();
      properties.putAll( map );
    }

    return properties;
  }
}